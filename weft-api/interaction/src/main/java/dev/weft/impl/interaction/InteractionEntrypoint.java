package dev.weft.impl.interaction;

import dev.weft.api.ModInitializer;
import dev.weft.api.interaction.UseBlockCallback;

import java.util.Objects;

public final class InteractionEntrypoint implements ModInitializer {
    @Override public void onInitialize() { Objects.requireNonNull(UseBlockCallback.EVENT); }
}
