package dev.weft.api;

/** Common entrypoint listed under {@code entrypoints.main} in a mod manifest. */
@FunctionalInterface
public interface ModInitializer {
    /** Runs once after vanilla fills the built-in registries and before they freeze. Do not reference client classes here. */
    void onInitialize();
}
