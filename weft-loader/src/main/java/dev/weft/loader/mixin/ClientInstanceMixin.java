package dev.weft.loader.mixin;

import dev.weft.loader.launch.Entrypoints;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = LifecycleTargets.MINECRAFT, remap = false)
abstract class ClientInstanceMixin {
    @Inject(method = LifecycleTargets.CLIENT_INIT,
            at = @At(value = "FIELD", target = LifecycleTargets.CLIENT_INSTANCE, opcode = Opcodes.PUTSTATIC,
                    shift = At.Shift.AFTER), require = 1)
    private void weft$publishClient(CallbackInfo callback) {
        Entrypoints.publishGameInstance(this);
    }
}
