package dev.weft.impl.event;

import dev.weft.api.ModInitializer;
import dev.weft.api.event.Event;

import java.util.Objects;

public final class EventEntrypoint implements ModInitializer {
    @Override public void onInitialize() { Objects.requireNonNull(Event.DEFAULT_PHASE); }
}
