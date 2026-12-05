package dev.weft.api.loader;

import dev.weft.api.ModInitializer;

/** Opt-in typed initializer for the existing {@code main} manifest entrypoint. */
@FunctionalInterface
public interface ContextualModInitializer extends ModInitializer {
    /** Initializes common mod code with its own context before built-in registries freeze. */
    void onInitialize(ModContext context);

    /** Loader bridge that binds the existing initializer contract to {@link ModContext#current()}. */
    @Override default void onInitialize() {
        onInitialize(ModContext.current());
    }
}
