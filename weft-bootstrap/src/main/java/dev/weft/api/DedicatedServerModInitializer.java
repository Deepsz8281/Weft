package dev.weft.api;

/** Physical-dedicated-server entrypoint listed under {@code entrypoints.server}. */
@FunctionalInterface
public interface DedicatedServerModInitializer {
    /** Runs once after bootstrap and before dedicated world loading. This phase does not run in single-player. */
    void onInitializeServer();
}
