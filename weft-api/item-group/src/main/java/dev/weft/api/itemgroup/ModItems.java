package dev.weft.api.itemgroup;

import dev.weft.api.loader.ModContext;
import dev.weft.api.registry.RegistryHelper;
import dev.weft.impl.itemgroup.ItemAssets;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;

import java.util.Objects;
import java.util.function.Function;

/** Registers simple items with a creative tab and a matching resource declaration for Weft datagen. */
public final class ModItems {
    private ModItems() {}

    /**
     * Registers a plain item before freeze, adds it to the tab and declares its flat model and
     * English translation for {@code runDatagen}. The texture file must be provided separately.
     *
     * @param context the current common initializer's context
     * @param path the item path within this mod's namespace
     * @param tab the creative tab to add the item to
     * @param englishName the {@code en_us} display name
     * @return the registered item
     */
    public static Item register(ModContext context, String path, ResourceKey<CreativeModeTab> tab, String englishName) {
        return register(context, path, tab, englishName, Item::new, new Item.Properties());
    }

    /**
     * Registers a custom item with fresh properties. The factory receives the registry key on those
     * properties. Datagen emits both model JSON files and {@code en_us}, not the texture PNG.
     *
     * @param context the current common initializer's context
     * @param path the item path within this mod's namespace
     * @param tab the creative tab to add the item to
     * @param englishName the {@code en_us} display name
     * @param factory the item constructor
     * @param properties fresh item properties
     * @param <I> the item subtype
     * @return the registered item
     */
    public static <I extends Item> I register(ModContext context, String path, ResourceKey<CreativeModeTab> tab,
                                              String englishName, Function<Item.Properties, I> factory, Item.Properties properties) {
        var current = ModContext.current();
        if (context.phase() != ModContext.Phase.MAIN || current.phase() != ModContext.Phase.MAIN
                || !context.modId().equals(current.modId())) {
            throw new IllegalStateException("Register mod items in their own common initializer");
        }
        var id = context.id(path);
        for (String part : path.split("/", -1)) {
            if (part.isEmpty() || part.endsWith(".")) throw new IllegalArgumentException("Invalid item path: " + path);
        }
        Objects.requireNonNull(tab, "tab");
        if (englishName.isBlank()) throw new IllegalArgumentException("Missing en_us display name for " + id);
        I item = RegistryHelper.registerItem(context.modId(), path, factory, properties);
        ItemGroupEvents.modifyEntries(tab).register((parameters, entries) -> entries.accept(item));
        if (current.isDataGeneration()) ItemAssets.declare(id, item.getDescriptionId(), englishName);
        return item;
    }
}
