package dev.weft.impl.itemgroup;

import dev.weft.api.ModInitializer;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.Objects;

public final class ItemGroupEntrypoint implements ModInitializer {
    @Override public void onInitialize() { Objects.requireNonNull(BuiltInRegistries.CREATIVE_MODE_TAB); }
}
