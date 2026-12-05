package dev.weft.examplemod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = TitleScreenTarget.CLASS, remap = false)
abstract class TitleScreenMixin {
    @Inject(method = TitleScreenTarget.METHOD + TitleScreenTarget.DESCRIPTOR,
            at = @At("HEAD"), require = 1, remap = false)
    private void exampleMod$onOpen(CallbackInfo callback) {
        System.out.println("[ExampleMod] Mixin aktiv!");
    }
}
