package dev.weft.api.interaction;

import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Objects;

/** Intercepts ordinary right-clicks on blocks on the client and on the logical server. */
@FunctionalInterface
public interface UseBlockCallback {
    /**
     * Runs before vanilla block/item use, after the relevant vanilla interaction checks.
     * {@code PASS} tries the next listener, then vanilla. A consuming client result forwards the
     * interaction to the server without vanilla client prediction; other non-pass results suppress
     * this block-use packet. Make authoritative changes only on the logical server.
     */
    Event<UseBlockCallback> EVENT = EventFactory.createArrayBacked(UseBlockCallback.class, listeners -> (player, level, hand, hit) -> {
        for (var listener : listeners) {
            var result = Objects.requireNonNull(listener.use(player, level, hand, hit), "interaction result");
            if (!(result instanceof InteractionResult.Pass)) return result;
        }
        return InteractionResult.PASS;
    });

    /** Handles a use attempt on the block described by {@code hit}, returning a non-null result. */
    InteractionResult use(Player player, Level level, InteractionHand hand, BlockHitResult hit);
}
