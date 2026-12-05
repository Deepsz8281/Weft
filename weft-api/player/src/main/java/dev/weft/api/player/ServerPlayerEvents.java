package dev.weft.api.player;

import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

/** Server-side player life-cycle events. Fire on the server thread. */
public final class ServerPlayerEvents {
    /**
     * After Vanilla has created and placed the new player entity on respawn or on returning from the End.
     * Copy custom per-player data from {@code oldPlayer} to {@code newPlayer} here.
     */
    public static final Event<AfterRespawn> AFTER_RESPAWN = EventFactory.createArrayBacked(AfterRespawn.class,
            listeners -> (oldPlayer, newPlayer, alive) -> {
                for (var listener : listeners) listener.afterRespawn(oldPlayer, newPlayer, alive);
            });
    /** After Vanilla has processed a player's death (drops, death message, statistics). */
    public static final Event<AfterDeath> AFTER_DEATH = EventFactory.createArrayBacked(AfterDeath.class,
            listeners -> (player, source) -> {
                for (var listener : listeners) listener.afterDeath(player, source);
            });

    private ServerPlayerEvents() {}

    /** Receives a respawned player. */
    @FunctionalInterface public interface AfterRespawn {
        /**
         * Handles a respawn.
         *
         * @param alive {@code true} when the player was not dead (for example after leaving the End)
         */
        void afterRespawn(ServerPlayer oldPlayer, ServerPlayer newPlayer, boolean alive);
    }

    /** Receives a dead player. */
    @FunctionalInterface public interface AfterDeath {
        /** Handles a death. */
        void afterDeath(ServerPlayer player, DamageSource source);
    }
}
