package dev.weft.api.client;

import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import dev.weft.impl.client.ScreenWidgets;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

/** Lifecycle events for client screens. */
public final class ScreenEvents {
    /**
     * Fires after the screen's own initialization has added its widgets and before vanilla assigns focus.
     * Fires again when vanilla clears and rebuilds widgets (often on resize), not when it only repositions them.
     */
    public static final Event<AfterInit> AFTER_INIT = EventFactory.createArrayBacked(AfterInit.class, listeners -> (screen, width, height) -> {
        for (var listener : listeners) listener.afterInit(screen, width, height);
    });

    private ScreenEvents() {}

    /** Adds a renderable, interactive and narratable widget to a screen. Use this from {@link #AFTER_INIT}. */
    public static <T extends AbstractWidget> T addWidget(Screen screen, T widget) {
        ((ScreenWidgets) screen).weft$addWidget(widget);
        return widget;
    }

    /** Receives a screen and its current dimensions in GUI pixels. */
    @FunctionalInterface public interface AfterInit {
        /** Adds widgets for this screen initialization. */
        void afterInit(Screen screen, int width, int height);
    }
}
