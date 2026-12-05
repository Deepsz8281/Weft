package dev.weft.impl.networking;

import dev.weft.api.networking.DispatchThread;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.PacketListener;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayChannels {
    public static final Types S2C = new Types("S2C");
    public static final ServerTypes C2S = new ServerTypes();
    static final int MAX_ID_LENGTH = 128;
    static final int MAX_CHANNELS = 200; // 200 * (128 + String length prefix) fits the C2S payload limit.

    private PlayChannels() {}

    public static boolean isVanillaOrReserved(Identifier id) {
        return id.getNamespace().equals("minecraft") || id.getNamespace().equals("weft");
    }

    public static class Types {
        private final Map<Identifier, StreamCodec<? super RegistryFriendlyByteBuf, ? extends CustomPacketPayload>> codecs = new ConcurrentHashMap<>();
        private final String direction;

        Types(String direction) { this.direction = direction; }

        public <T extends CustomPacketPayload> void registerType(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
            var id = type.id();
            if (isVanillaOrReserved(id) || id.toString().length() > MAX_ID_LENGTH) {
                throw new IllegalArgumentException("Invalid " + direction + " mod payload ID: " + id);
            }
            if (codecs.putIfAbsent(id, Objects.requireNonNull(codec, "codec")) != null) {
                throw new IllegalArgumentException("Duplicate " + direction + " codec: " + id);
            }
        }

        public boolean canSend(Connection connection, PacketListener listener, CustomPacketPayload.Type<?> type) {
            return connection.isConnected() && connection.getPacketListener() == listener && listener.protocol() == ConnectionProtocol.PLAY
                    && listener.isAcceptingMessages() && codec(type.id()) != null && Negotiation.state(connection).knows(type.id());
        }

        StreamCodec<? super RegistryFriendlyByteBuf, ? extends CustomPacketPayload> codec(Identifier id) { return codecs.get(id); }
    }

    public static final class ServerTypes extends Types {
        public final Receivers<MinecraftServer, ServerPlayer> receivers = new Receivers<>(this);
        private ServerTypes() { super("C2S"); }

        public <T extends CustomPacketPayload> void registerReceiver(CustomPacketPayload.Type<T> type, DispatchThread thread,
                                                                      Receiver<T, MinecraftServer, ServerPlayer> handler) {
            receivers.registerReceiver(type, thread, handler);
        }
    }

    public static final class Receivers<A, B> {
        private final Types types;
        private final Map<Identifier, Received<A, B>> receivers = new ConcurrentHashMap<>();

        public Receivers(Types types) { this.types = types; }

        public synchronized <T extends CustomPacketPayload> void registerReceiver(CustomPacketPayload.Type<T> type, DispatchThread thread,
                                                                                   Receiver<T, A, B> handler) {
            var id = type.id();
            if (types.codec(id) == null) throw new IllegalArgumentException("Register codec before receiver: " + id);
            if (receivers.containsKey(id)) throw new IllegalArgumentException("Duplicate receiver: " + id);
            if (receivers.size() >= MAX_CHANNELS) throw new IllegalStateException("Too many " + types.direction + " Weft receivers (limit " + MAX_CHANNELS + ")");
            receivers.put(id, new Received<>(Objects.requireNonNull(thread, "dispatch thread"), erase(Objects.requireNonNull(handler))));
        }

        public synchronized Set<Identifier> ids() { return Set.copyOf(receivers.keySet()); }

        public Received<A, B> get(CustomPacketPayload payload) { return receivers.get(payload.type().id()); }

        public boolean claims(CustomPacketPayload payload) { return types.codec(payload.type().id()) != null; }

        @SuppressWarnings("unchecked")
        private static <T extends CustomPacketPayload, A, B> Receiver<CustomPacketPayload, A, B> erase(Receiver<T, A, B> receiver) {
            return (payload, first, second) -> receiver.receive((T) payload, first, second);
        }
    }

    @FunctionalInterface public interface Receiver<T extends CustomPacketPayload, A, B> {
        void receive(T payload, A first, B second);
    }

    public record Received<A, B>(DispatchThread thread, Receiver<CustomPacketPayload, A, B> receiver) {}
}
