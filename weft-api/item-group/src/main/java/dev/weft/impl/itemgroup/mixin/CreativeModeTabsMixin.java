package dev.weft.impl.itemgroup.mixin;

import dev.weft.impl.itemgroup.CustomTabs;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.LinkedHashSet;
import java.util.Set;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.world.item.CreativeModeTabs
@Mixin(value = CreativeModeTabs.class, remap = false)
abstract class CreativeModeTabsMixin {
    // Vanilla validates one fixed grid. Our builder guarantees unique slots per additional page.
    @Redirect(method = "validate()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/Registry;registryKeySet()Ljava/util/Set;"), require = 1)
    private static Set<ResourceKey<CreativeModeTab>> weft$validateVanillaPage(Registry<CreativeModeTab> registry) {
        var vanilla = new LinkedHashSet<>(registry.registryKeySet());
        vanilla.removeIf(key -> CustomTabs.page(key) != 0);
        return vanilla;
    }
}
