package dev.weft.loader.mixin;

import dev.weft.loader.launch.Entrypoints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.invoke.MethodHandles;

@Mixin(targets = LifecycleTargets.REGISTRIES, remap = false)
abstract class RegistryBootstrapMixin {
    @Inject(method = LifecycleTargets.FREEZE, at = @At("HEAD"), require = 1)
    private static void weft$initializeCommon(CallbackInfo callback) {
        Entrypoints.startCommon(MethodHandles.lookup().lookupClass());
    }

    @Inject(method = LifecycleTargets.BOOTSTRAP, at = @At("RETURN"), require = 1)
    private static void weft$completeRegistryBootstrap(CallbackInfo callback) {
        Entrypoints.completeRegistryBootstrap(MethodHandles.lookup().lookupClass());
    }
}
