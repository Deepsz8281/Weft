package dev.weft.api.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.weft.impl.client.KeyMappings;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** Adds configurable controls during {@code ClientModInitializer.onInitializeClient}. */
public final class KeyMappingHelper {
    private KeyMappingHelper() {}

    /** Registers a category with the translation key {@code key.category.<namespace>.<path>}. */
    public static KeyMapping.Category registerCategory(Identifier id) { return KeyMappings.registerCategory(id); }

    /**
     * Registers a mapping with the translation key {@code key.<namespace>.<path>}. The returned mapping
     * supports vanilla's {@link KeyMapping#consumeClick()} and is saved in the user's controls.
     */
    public static KeyMapping register(Identifier id, InputConstants.Type type, int defaultKey, KeyMapping.Category category) {
        return KeyMappings.register(id, type, defaultKey, category);
    }
}
