package dev.weft.api.interaction;

import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Objects;

/** Intercepts ordinary main-hand entity attacks, not sweeping secondary hits or piercing-weapon actions. */
@FunctionalInterface
public interface AttackEntityCallback {
    /**
     * {@code PASS} tries the next listener, then vanilla. Other results suppress the vanilla attack
     * on this side. A consuming client result still forwards the attack packet; other non-pass
     * results suppress the packet. Vanilla input can still animate the arm. The server validates the target first.
     */
    Event<AttackEntityCallback> EVENT = EventFactory.createArrayBacked(AttackEntityCallback.class, listeners -> (player, level, target) -> {
        for (var listener : listeners) {
            var result = Objects.requireNonNull(listener.attack(player, level, target), "interaction result");
            if (!(result instanceof InteractionResult.Pass)) return result;
        }
        return InteractionResult.PASS;
    });

    /** Handles an attempt to attack {@code target}, returning a non-null result. */
    InteractionResult attack(Player player, Level level, Entity target);
}
