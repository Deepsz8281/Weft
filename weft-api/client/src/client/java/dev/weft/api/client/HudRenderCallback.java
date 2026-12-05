package dev.weft.api.client;

import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Adds elements to the in-game HUD on the client render thread. */
@FunctionalInterface
public interface HudRenderCallback {
    /** Fires after vanilla HUD extraction while the HUD is visible. Does not fire on the level loading screen. */
    Event<HudRenderCallback> EVENT = EventFactory.createArrayBacked(HudRenderCallback.class, listeners -> (graphics, delta) -> {
        for (var listener : listeners) listener.extract(graphics, delta);
    });

    /** Submits render state for this frame; do not retain the extractor. */
    void extract(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker);
}
