package dev.weft.impl.client.mixin;

import dev.weft.api.client.ScreenEvents;
import dev.weft.impl.client.ScreenWidgets;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// VERIFY: javap -classpath "$client" -p -c -s net.minecraft.client.gui.screens.Screen
@Mixin(value = Screen.class, remap = false)
abstract class ScreenMixin implements ScreenWidgets {
    @Shadow public int width;
    @Shadow public int height;
    @Shadow protected abstract <T extends GuiEventListener & Renderable & NarratableEntry> T addRenderableWidget(T widget);

    @Override public void weft$addWidget(AbstractWidget widget) { addRenderableWidget(widget); }

    @Inject(method = {"init(II)V", "rebuildWidgets()V"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;init()V", shift = At.Shift.AFTER), require = 2)
    private void weft$afterInit(CallbackInfo callback) {
        ScreenEvents.AFTER_INIT.invoker().afterInit((Screen) (Object) this, width, height);
    }
}
