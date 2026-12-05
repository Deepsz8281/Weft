package dev.weft.api.player;

import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

/** Client play-connection events. Fire on the client thread. */
public final class ClientPlayConnectionEvents {
    /** After the client handled the login packet; {@code Minecraft.player} and the level exist. */
    public static final Event<Join> JOIN = EventFactory.createArrayBacked(Join.class, listeners -> (handler, client) -> {
        for (var listener : listeners) listener.onJoin(handler, client);
    });
    /** Once, when the play connection closes, before the level is cleared. */
    public static final Event<Disconnect> DISCONNECT = EventFactory.createArrayBacked(Disconnect.class, listeners -> (handler, client) -> {
        for (var listener : listeners) listener.onDisconnect(handler, client);
    });

    private ClientPlayConnectionEvents() {}

    /** Receives a joined connection. */
    @FunctionalInterface public interface Join {
        /** Handles a joined world or server. */
        void onJoin(ClientPacketListener handler, Minecraft client);
    }

    /** Receives a closing connection. */
    @FunctionalInterface public interface Disconnect {
        /** Handles leaving a world or server. */
        void onDisconnect(ClientPacketListener handler, Minecraft client);
    }
}
