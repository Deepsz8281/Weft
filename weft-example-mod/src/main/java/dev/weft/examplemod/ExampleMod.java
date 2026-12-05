package dev.weft.examplemod;

import dev.weft.api.ModInitializer;

public final class ExampleMod implements ModInitializer {
    @Override
    public void onInitialize() {
        System.out.println("[ExampleMod] Hello from Weft!");
    }
}
