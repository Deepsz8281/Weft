package dev.weft.api.networking;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;

/**
 * Registers Play channels for ordinary Java records, without implementing {@link CustomPacketPayload}.
 * Register the same ID, direction and wire codec in common initialization on both peers. These use
 * Weft Play negotiation, not Fabric networking or Configuration payloads.
 */
public final class RecordPayload {
    private RecordPayload() {}

    /** Registers a server-to-client channel for the given record codec. */
    public static <T extends Record> ToClient<T> toClient(Identifier id, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        var channel = new ToClient<T>(type(id));
        PayloadTypeRegistry.registerPlayS2C(channel.type, wrap(channel.type, codec));
        return channel;
    }

    /** Registers a client-to-server channel for the given record codec. */
    public static <T extends Record> ToServer<T> toServer(Identifier id, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        var channel = new ToServer<T>(type(id));
        PayloadTypeRegistry.registerPlayC2S(channel.type, wrap(channel.type, codec));
        return channel;
    }

    /** A typed channel from the logical server to a client. Register its receiver in client code. */
    public static final class ToClient<T extends Record> {
        private final CustomPacketPayload.Type<Wire<T>> type;

        private ToClient(CustomPacketPayload.Type<Wire<T>> type) { this.type = type; }

        /** Returns the network channel identifier. */
        public Identifier id() { return type.id(); }

        /**
         * Sends from the server thread if this player negotiated the channel.
         *
         * @param player the recipient
         * @param value the record to send
         * @return whether the message was queued (not whether the peer processed it)
         */
        public boolean send(ServerPlayer player, T value) {
            return ServerPlayNetworking.trySend(player, new Wire<>(type, value));
        }

        CustomPacketPayload.Type<Wire<T>> type() { return type; }
    }

    /** A typed channel from the client to the logical server. Send from client code. */
    public static final class ToServer<T extends Record> {
        private final CustomPacketPayload.Type<Wire<T>> type;

        private ToServer(CustomPacketPayload.Type<Wire<T>> type) { this.type = type; }

        /** Returns the network channel identifier. */
        public Identifier id() { return type.id(); }

        /** Installs the server-thread receiver. Register exactly once, before any clients connect. */
        public void receive(ServerHandler<T> handler) {
            Objects.requireNonNull(handler, "handler");
            ServerPlayNetworking.registerGlobalReceiver(type, (wire, server, player) -> handler.receive(wire.value(), server, player));
        }

        Wire<T> packet(T value) { return new Wire<>(type, value); }
    }

    /** Receives a decoded record on the logical server's game thread. */
    @FunctionalInterface
    public interface ServerHandler<T extends Record> {
        /** Handles the record. Treat all of its fields as untrusted client input. */
        void receive(T value, MinecraftServer server, ServerPlayer player);
    }

    private static <T extends Record> CustomPacketPayload.Type<Wire<T>> type(Identifier id) {
        return new CustomPacketPayload.Type<>(Objects.requireNonNull(id, "id"));
    }

    private static <T extends Record> StreamCodec<? super RegistryFriendlyByteBuf, Wire<T>> wrap(
            CustomPacketPayload.Type<Wire<T>> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        return codec.map(value -> new Wire<>(type, value), Wire::value);
    }

    record Wire<T extends Record>(Type<Wire<T>> type, T value) implements CustomPacketPayload {
        Wire { Objects.requireNonNull(value, "value"); }
    }
}
