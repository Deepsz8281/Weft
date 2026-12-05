package dev.weft.impl.resource.mixin;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Collection;

// VERIFY: javap -classpath "$fabricResourceLoaderV1" -p -c -s net.fabricmc.fabric.impl.resource.pack.ModPackResourcesUtil
@Pseudo
@Mixin(targets = "net.fabricmc.fabric.impl.resource.pack.ModPackResourcesUtil", remap = false)
abstract class FabricModPacksMixin {
    @Redirect(method = "getModResourcePacks(Lnet/fabricmc/loader/api/FabricLoader;Lnet/minecraft/server/packs/PackType;Ljava/lang/String;)Ljava/util/List;",
            at = @At(value = "INVOKE", target = "Lnet/fabricmc/loader/api/FabricLoader;getAllMods()Ljava/util/Collection;"),
            require = 1)
    private static Collection<ModContainer> weft$excludeNativeModPacks(FabricLoader loader) {
        // Filter pack discovery only. Native mods remain visible to Fabric's public mod/container APIs.
        return loader.getAllMods().stream().filter(mod -> !mod.getMetadata().getType().equals("weft")).toList();
    }
}
