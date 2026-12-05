package dev.weft.examplemod.mixin;

import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TitleScreen.class, remap = false)
abstract class TitleScreenMixin {
    // Verified with javap against Mojang's 26.1.2 client JAR.
    @Inject(method = "added()V", at = @At("HEAD"), require = 1, remap = false)
    private void exampleMod$onOpen(CallbackInfo callback) {
        System.out.println("[ExampleMod] Mixin aktiv!");
    }
}
