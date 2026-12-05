package weft.fixture;

import dev.weft.api.ClientModInitializer;
import dev.weft.api.DedicatedServerModInitializer;
import dev.weft.api.ModInitializer;
import dev.weft.loader.launch.Entrypoints;

public final class LifecycleEntrypoint implements ModInitializer, ClientModInitializer, DedicatedServerModInitializer {
    public LifecycleEntrypoint() {
        if (!Entrypoints.currentContext(getClass()).mod().id().equals("fixture")) {
            throw new AssertionError("Constructor did not get its own context");
        }
    }

    @Override public void onInitialize() { record("main"); }
    @Override public void onInitializeClient() { record("client"); }
    @Override public void onInitializeServer() { record("server"); }

    private void record(String phase) {
        var context = Entrypoints.currentContext(getClass());
        if (!context.mod().id().equals("fixture") || !context.phase().equals(phase) || context.dataGeneration()) {
            throw new AssertionError("Wrong context for " + phase + ": " + context);
        }
        if (Boolean.getBoolean("weft.fixture.failEntrypoint")) throw new IllegalStateException("deliberate entrypoint failure");
        if (!Boolean.getBoolean("weft.fixture.bootstrapped")) {
            throw new AssertionError("Entrypoint ran before bootstrap");
        }
        if (Boolean.getBoolean("weft.fixture.frozen") == phase.equals("main")) {
            throw new AssertionError("Entrypoint ran on the wrong side of registry freeze: " + phase);
        }
        if (Thread.currentThread().getContextClassLoader() != getClass().getClassLoader()) {
            throw new AssertionError("Entrypoint ran without the game context class loader");
        }
        System.out.println("fixture: " + phase);
    }
}
