package dev.weft.impl.registry;

import dev.weft.api.ModInitializer;
import net.minecraft.core.registries.BuiltInRegistries;

public final class RegistryEntrypoint implements ModInitializer {
    @Override public void onInitialize() {
        if (RegistryBootstrap.frozen(BuiltInRegistries.ITEM)) throw new IllegalStateException("Weft main entrypoints ran after registry freeze");
    }
}
