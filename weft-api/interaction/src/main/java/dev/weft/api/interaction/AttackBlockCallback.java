package dev.weft.api.interaction;

import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Objects;

/** Intercepts the main-hand start of a block break, not each progress tick or the finish packet. */
@FunctionalInterface
public interface AttackBlockCallback {
    /**
     * {@code PASS} tries the next listener, then vanilla. Other results suppress vanilla breaking
     * on this side. A consuming client result still forwards the start action; other non-pass
     * results suppress the packet. Vanilla input can still animate the arm. Server permission checks apply.
     */
    Event<AttackBlockCallback> EVENT = EventFactory.createArrayBacked(AttackBlockCallback.class, listeners -> (player, level, pos, face) -> {
        for (var listener : listeners) {
            var result = Objects.requireNonNull(listener.attack(player, level, pos, face), "interaction result");
            if (!(result instanceof InteractionResult.Pass)) return result;
        }
        return InteractionResult.PASS;
    });

    /** Handles the start of a break on {@code pos} at {@code face}, returning a non-null result. */
    InteractionResult attack(Player player, Level level, BlockPos pos, Direction face);
}
