package dev.weft.impl.client.mixin;

import dev.weft.api.client.HudRenderCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// VERIFY: javap -classpath "$client" -p -c -s net.minecraft.client.gui.Gui
@Mixin(value = Gui.class, remap = false)
abstract class GuiMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At("RETURN"), require = 1)
    private void weft$extractHud(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo callback) {
        if (!minecraft.options.hideGui && !(minecraft.screen instanceof LevelLoadingScreen)) {
            HudRenderCallback.EVENT.invoker().extract(graphics, delta);
        }
    }
}
