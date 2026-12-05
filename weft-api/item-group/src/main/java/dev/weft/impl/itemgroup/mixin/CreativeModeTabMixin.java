package dev.weft.impl.itemgroup.mixin;

import dev.weft.api.itemgroup.ItemGroupEntries;
import dev.weft.api.itemgroup.ItemGroupEvents;
import dev.weft.impl.itemgroup.CustomTabs;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;
import java.util.Set;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.world.item.CreativeModeTab
@Mixin(value = CreativeModeTab.class, remap = false)
abstract class CreativeModeTabMixin {
    @Shadow private Collection<ItemStack> displayItems;
    @Shadow private Set<ItemStack> displayItemsSearchTab;

    // Vanilla's Output type is protected. Append to the same collections after vanilla fills them.
    @Inject(method = "buildContents(Lnet/minecraft/world/item/CreativeModeTab$ItemDisplayParameters;)V", at = @At("RETURN"), require = 1)
    private void weft$appendEntries(CreativeModeTab.ItemDisplayParameters parameters, CallbackInfo callback) {
        var key = BuiltInRegistries.CREATIVE_MODE_TAB.getResourceKey((CreativeModeTab) (Object) this).orElse(null);
        if (key == null) return;
        ItemGroupEntries output = stack -> {
            if (stack.getCount() != 1) throw new IllegalArgumentException(key.identifier() + ": creative stack size must be exactly one");
            if (!stack.getItem().isEnabled(parameters.enabledFeatures())) return;
            if (!displayItems.add(stack)) throw new IllegalStateException(key.identifier() + ": duplicate creative stack " + stack);
            displayItemsSearchTab.add(stack);
        };
        var generator = CustomTabs.generator(key);
        if (generator != null) generator.modify(parameters, output);
        ItemGroupEvents.modifyEntries(key).invoker().modify(parameters, output);
    }
}
