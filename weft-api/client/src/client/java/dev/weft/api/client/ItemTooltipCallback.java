package dev.weft.api.client;

import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Edits item tooltips on the client. */
@FunctionalInterface
public interface ItemTooltipCallback {
    /** Fires after Vanilla built a visible tooltip. Not called when the stack hides its tooltip. */
    Event<ItemTooltipCallback> EVENT = EventFactory.createArrayBacked(ItemTooltipCallback.class,
            listeners -> (stack, context, flag, lines) -> {
                for (var listener : listeners) listener.getTooltip(stack, context, flag, lines);
            });

    /** Adds, removes or reorders lines; index 0 is the item name. */
    void getTooltip(ItemStack stack, Item.TooltipContext context, TooltipFlag flag, List<Component> lines);
}
