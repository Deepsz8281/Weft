package dev.weft.loader.mixin;

import dev.weft.loader.launch.Entrypoints;
import dev.weft.loader.launch.LaunchSide;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.invoke.MethodHandles;

@Mixin(targets = LifecycleTargets.CLIENT, remap = false)
abstract class ClientLifecycleMixin {
    @Inject(method = LifecycleTargets.CLIENT_BOOTSTRAP, at = @At("RETURN"), require = 1)
    private static void weft$initializeClient(CallbackInfo callback) {
        Entrypoints.startSide(LaunchSide.CLIENT, MethodHandles.lookup().lookupClass());
    }
}
