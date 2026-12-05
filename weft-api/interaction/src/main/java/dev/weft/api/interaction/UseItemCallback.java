package dev.weft.api.interaction;

import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Objects;

/** Intercepts ordinary item use (the vanilla use-item path, not use-on-block or use-on-entity). */
@FunctionalInterface
public interface UseItemCallback {
    /**
     * Runs after vanilla's spectator and cooldown checks. {@code PASS} tries the next listener,
     * then vanilla. Other results replace item use on this side. A consuming client result forwards
     * a use-item packet; other non-pass results suppress this packet. Apply authoritative changes on the server.
     */
    Event<UseItemCallback> EVENT = EventFactory.createArrayBacked(UseItemCallback.class, listeners -> (player, level, hand) -> {
        for (var listener : listeners) {
            var result = Objects.requireNonNull(listener.use(player, level, hand), "interaction result");
            if (!(result instanceof InteractionResult.Pass)) return result;
        }
        return InteractionResult.PASS;
    });

    /** Handles use of the item held in {@code hand}, returning a non-null result. */
    InteractionResult use(Player player, Level level, InteractionHand hand);
}
