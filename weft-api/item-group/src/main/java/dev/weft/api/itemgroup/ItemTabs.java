package dev.weft.api.itemgroup;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;

/** Named keys for creative tabs without accessing their private fields in Minecraft. */
public final class ItemTabs {
    /** Vanilla's Ingredients tab. */
    public static final ResourceKey<CreativeModeTab> INGREDIENTS = vanilla("ingredients");

    private ItemTabs() {}

    /** Returns the key for a vanilla creative tab (does not check that it exists). */
    public static ResourceKey<CreativeModeTab> vanilla(String path) {
        return ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace(path));
    }
}
