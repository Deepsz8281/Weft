package dev.weft.loader.mixin;

import dev.weft.loader.launch.Entrypoints;
import dev.weft.loader.launch.LaunchSide;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.invoke.MethodHandles;

@Mixin(targets = LifecycleTargets.SERVER, remap = false)
abstract class ServerLifecycleMixin {
    @Inject(method = LifecycleTargets.SERVER_MAIN,
            at = @At(value = "INVOKE", target = LifecycleTargets.VALIDATE, shift = At.Shift.AFTER), require = 1)
    private static void weft$initializeServer(CallbackInfo callback) {
        Entrypoints.startSide(LaunchSide.SERVER, MethodHandles.lookup().lookupClass());
    }
}
