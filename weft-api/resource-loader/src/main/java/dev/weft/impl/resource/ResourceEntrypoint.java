package dev.weft.impl.resource;

import dev.weft.api.ModInitializer;

public final class ResourceEntrypoint implements ModInitializer {
    @Override public void onInitialize() { ModPacks.initialize(); }
}
