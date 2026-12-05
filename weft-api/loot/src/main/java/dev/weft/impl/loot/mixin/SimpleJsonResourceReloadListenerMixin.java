package dev.weft.impl.loot.mixin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import dev.weft.impl.loot.LootModifications;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

// ReloadableServerRegistries.scheduleRegistryLoad scans each loot data type with this overload.
// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener
@Mixin(value = SimpleJsonResourceReloadListener.class, remap = false)
abstract class SimpleJsonResourceReloadListenerMixin {
    @Inject(method = "scanDirectory(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/resources/ResourceKey;Lcom/mojang/serialization/DynamicOps;Lcom/mojang/serialization/Codec;Ljava/util/Map;)V",
            at = @At("RETURN"), require = 1)
    private static <T> void weft$modifyLoot(ResourceManager manager, ResourceKey<? extends Registry<T>> registryKey,
                                            DynamicOps<?> ops, Codec<T> codec, Map<Identifier, T> result, CallbackInfo callback) {
        if (registryKey.equals(Registries.LOOT_TABLE)) {
            LootModifications.apply(result);
        }
    }
}
