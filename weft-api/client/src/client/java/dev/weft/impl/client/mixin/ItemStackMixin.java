package dev.weft.impl.client.mixin;

import dev.weft.api.client.ItemTooltipCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

// VERIFY: javap -classpath "$client" -p -c -s net.minecraft.world.item.ItemStack
@Mixin(value = ItemStack.class, remap = false)
abstract class ItemStackMixin {
    @Inject(method = "getTooltipLines(Lnet/minecraft/world/item/Item$TooltipContext;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/TooltipFlag;)Ljava/util/List;",
            at = @At("RETURN"), require = 1)
    private void weft$tooltip(Item.TooltipContext context, Player player, TooltipFlag flag,
                              CallbackInfoReturnable<List<Component>> callback) {
        // Hidden tooltips return immutable constants; only the normal path builds a mutable list.
        if (callback.getReturnValue() instanceof ArrayList<Component> lines) {
            ItemTooltipCallback.EVENT.invoker().getTooltip((ItemStack) (Object) this, context, flag, lines);
        }
    }
}
