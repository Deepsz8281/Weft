package dev.weft.api;

/** Physical-client entrypoint listed under {@code entrypoints.client}. */
@FunctionalInterface
public interface ClientModInitializer {
    /** Runs once after the client bootstrap, before the Minecraft instance and its options are created. */
    void onInitializeClient();
}
