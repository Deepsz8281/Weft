package dev.weft.loader.mixin;

import dev.weft.loader.launch.Entrypoints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = LifecycleTargets.DEDICATED, remap = false)
abstract class DedicatedInstanceMixin {
    @Inject(method = LifecycleTargets.DEDICATED_INIT, at = @At("HEAD"), require = 1)
    private void weft$publishServer(CallbackInfoReturnable<Boolean> callback) {
        Entrypoints.publishGameInstance(this);
    }
}
