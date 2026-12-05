package dev.weft.api.networking;

import dev.weft.impl.networking.ClientReceivers;
import dev.weft.impl.networking.PlayChannels;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Registers and sends typed packets on the physical client. */
public final class ClientPlayNetworking {
    private ClientPlayNetworking() {}

    /** Registers the global S2C receiver, dispatched on the client thread. Register before joining a world. */
    public static <T extends CustomPacketPayload> void registerGlobalReceiver(CustomPacketPayload.Type<T> type, Handler<T> handler) {
        registerGlobalReceiver(type, DispatchThread.MAIN, handler);
    }

    /** Registers the global S2C receiver with an explicit dispatch thread. The S2C codec must already be registered. */
    public static <T extends CustomPacketPayload> void registerGlobalReceiver(CustomPacketPayload.Type<T> type, DispatchThread thread,
                                                                               Handler<T> handler) {
        java.util.Objects.requireNonNull(handler, "handler");
        ClientReceivers.S2C.registerReceiver(type, thread, (payload, client, listener) -> handler.receive(payload, client));
    }

    /** Returns whether the current Play connection advertised a server receiver for this locally registered C2S type. */
    public static boolean canSend(CustomPacketPayload.Type<?> type) {
        var listener = Minecraft.getInstance().getConnection();
        return listener != null && PlayChannels.C2S.canSend(listener.getConnection(), listener, type);
    }

    /** Sends a negotiated C2S payload. Throws before sending if the peer did not advertise the channel. */
    public static void send(CustomPacketPayload payload) {
        if (!trySend(payload)) {
            throw new IllegalStateException("Server did not negotiate C2S channel " + payload.type().id());
        }
    }

    /** Installs the client-thread record receiver. Register exactly once, before joining a world. */
    public static <T extends Record> void receive(RecordPayload.ToClient<T> channel, RecordHandler<T> handler) {
        java.util.Objects.requireNonNull(handler, "handler");
        registerGlobalReceiver(channel.type(), (wire, client) -> handler.receive(wire.value(), client));
    }

    /**
     * Sends from the client thread if the current Play connection negotiated this channel.
     *
     * @param channel the client-to-server channel
     * @param value the record to send
     * @param <T> the record type
     * @return whether the message was queued (not whether the peer processed it)
     */
    public static <T extends Record> boolean send(RecordPayload.ToServer<T> channel, T value) {
        return trySend(channel.packet(value));
    }

    private static boolean trySend(CustomPacketPayload payload) {
        var listener = Minecraft.getInstance().getConnection();
        if (listener == null || !PlayChannels.C2S.canSend(listener.getConnection(), listener, payload.type())) {
            return false;
        }
        listener.send(new ServerboundCustomPayloadPacket(payload));
        return true;
    }

    /** Receives a decoded S2C payload and the current client. */
    @FunctionalInterface public interface Handler<T extends CustomPacketPayload> {
        /** Handles the payload on the chosen thread. Treat all payload fields as untrusted. */
        void receive(T payload, Minecraft client);
    }

    /** Receives a decoded record on the client game thread. */
    @FunctionalInterface public interface RecordHandler<T extends Record> {
        /** Handles the record. Treat all of its fields as untrusted server input. */
        void receive(T value, Minecraft client);
    }
}
