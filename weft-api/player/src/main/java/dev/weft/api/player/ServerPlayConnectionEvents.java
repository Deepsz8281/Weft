package dev.weft.api.player;

import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Logical-server player connection events, including single-player and LAN guests. Fire on the server thread. */
public final class ServerPlayConnectionEvents {
    /** After a player has joined the player list and received the initial world state. */
    public static final Event<Join> JOIN = EventFactory.createArrayBacked(Join.class, listeners -> (player, server) -> {
        for (var listener : listeners) listener.onJoin(player, server);
    });
    /** Before a player is saved and removed from the player list. */
    public static final Event<Disconnect> DISCONNECT = EventFactory.createArrayBacked(Disconnect.class, listeners -> (player, server) -> {
        for (var listener : listeners) listener.onDisconnect(player, server);
    });

    private ServerPlayConnectionEvents() {}

    /** Receives a joined player. */
    @FunctionalInterface public interface Join {
        /** Handles a player that just joined. */
        void onJoin(ServerPlayer player, MinecraftServer server);
    }

    /** Receives a leaving player. */
    @FunctionalInterface public interface Disconnect {
        /** Handles a player that is about to be removed. */
        void onDisconnect(ServerPlayer player, MinecraftServer server);
    }
}
