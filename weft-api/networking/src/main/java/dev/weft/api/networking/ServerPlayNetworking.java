package dev.weft.api.networking;

import dev.weft.impl.networking.ConnectionAccess;
import dev.weft.impl.networking.Negotiation;
import dev.weft.impl.networking.PlayChannels;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Registers and sends typed packets on the logical server, including in single-player. */
public final class ServerPlayNetworking {
    private ServerPlayNetworking() {}

    /** Registers the global C2S receiver, dispatched on the server thread. Register before clients connect. */
    public static <T extends CustomPacketPayload> void registerGlobalReceiver(CustomPacketPayload.Type<T> type, Handler<T> handler) {
        registerGlobalReceiver(type, DispatchThread.MAIN, handler);
    }

    /** Registers the global C2S receiver with an explicit dispatch thread. The C2S codec must already be registered. */
    public static <T extends CustomPacketPayload> void registerGlobalReceiver(CustomPacketPayload.Type<T> type, DispatchThread thread,
                                                                               Handler<T> handler) {
        java.util.Objects.requireNonNull(handler, "handler");
        PlayChannels.C2S.registerReceiver(type, thread, handler::receive);
    }

    /**
     * Returns whether this player's current Play connection advertised a receiver for the locally registered S2C type.
     * This is a compatibility hint, not authentication. A vanilla peer always reports false.
     */
    public static boolean canSend(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        Connection connection = connection(player);
        return connection != null && PlayChannels.S2C.canSend(connection, player.connection, type);
    }

    /** Sends a negotiated S2C payload. Throws if the player cannot receive it; use {@link #canSend} first for optional channels. */
    public static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (!trySend(player, payload)) {
            throw new IllegalStateException("Client did not negotiate S2C channel " + payload.type().id());
        }
    }

    static boolean trySend(ServerPlayer player, CustomPacketPayload payload) {
        Connection connection = connection(player);
        if (connection == null || !PlayChannels.S2C.canSend(connection, player.connection, payload.type())) {
            return false;
        }
        player.connection.send(new ClientboundCustomPayloadPacket(payload));
        return true;
    }

    /**
     * Requires a registered S2C receiver before clients enter Play. Install this rule in initialization when
     * the mod adds registry content a vanilla client cannot interpret. The reason is shown to incompatible clients.
     */
    public static void requireClientReceiver(CustomPacketPayload.Type<?> type, Component reason) {
        Negotiation.requireClientReceiver(type, reason);
    }

    private static Connection connection(ServerPlayer player) {
        return player.connection == null ? null : ((ConnectionAccess) player.connection).weft$connection();
    }

    /** Receives a decoded C2S payload and the vanilla server and player for this connection. */
    @FunctionalInterface public interface Handler<T extends CustomPacketPayload> {
        /** Handles the payload on the chosen thread. Treat all payload fields as untrusted. */
        void receive(T payload, MinecraftServer server, ServerPlayer player);
    }
}
