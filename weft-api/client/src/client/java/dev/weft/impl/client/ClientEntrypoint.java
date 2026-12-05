package dev.weft.impl.client;

import dev.weft.api.ClientModInitializer;
import dev.weft.api.client.ScreenEvents;

import java.util.Objects;

public final class ClientEntrypoint implements ClientModInitializer {
    @Override public void onInitializeClient() { Objects.requireNonNull(ScreenEvents.AFTER_INIT); }
}
