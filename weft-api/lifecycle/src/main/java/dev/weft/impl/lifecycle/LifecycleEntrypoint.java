package dev.weft.impl.lifecycle;

import dev.weft.api.ModInitializer;
import dev.weft.api.lifecycle.ServerLifecycleEvents;

import java.util.Objects;

public final class LifecycleEntrypoint implements ModInitializer {
    @Override public void onInitialize() { Objects.requireNonNull(ServerLifecycleEvents.STARTING); }
}
