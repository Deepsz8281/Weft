package dev.weft.api.datagen;

import com.google.gson.JsonObject;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.Arrays;

/**
 * Collects Minecraft 26.1.2 resources for one mod namespace. Call it only on the datagen entrypoint
 * thread. Resource paths have no file extension (for example, {@code copper/ruby}); duplicate files
 * or translation keys fail rather than silently taking the last value.
 */
public interface DataOutput {
    /** Returns the namespace of generated files. */
    String namespace();

    /** Returns the registry lookup (built-ins after mod registration and vanilla dynamic registries, not world datapacks). */
    HolderLookup.Provider registries();

    /** Creates a resource ID in this mod's namespace. */
    default Identifier id(String path) { return Identifier.fromNamespaceAndPath(namespace(), path); }

    /** Writes a recipe using Minecraft's recipe codec. */
    void recipe(String path, Recipe<?> recipe);

    /** Writes a loot table using Minecraft's loot-table codec. */
    void lootTable(String path, LootTable table);

    /** Writes a tag for the key's registry. The tag key must belong to this output's namespace. */
    <T> void tag(TagKey<T> key, boolean replace, TagEntry... entries);

    /** Writes a non-replacing item tag with the given registered items as required entries. */
    default void itemTag(String path, Item... items) {
        var entries = Arrays.stream(items).map(item -> BuiltInRegistries.ITEM.getResourceKey(item).orElseThrow())
                .map(key -> TagEntry.element(key.identifier())).toArray(TagEntry[]::new);
        tag(TagKey.create(Registries.ITEM, id(path)), false, entries);
    }

    /**
     * Writes a flat item model and the client item definition that references it. Supply the PNG in
     * your ordinary resources and pass its texture ID without {@code textures/} or {@code .png}.
     */
    void generatedItemModel(String path, Identifier texture);

    /** Writes a custom item model under {@code models/item/} and its definition under {@code items/}. */
    void itemModel(String path, JsonObject model, JsonObject definition);

    /** Adds one translation to a locale such as {@code en_us}; entries of the same locale share a file. */
    void translation(String locale, String key, String value);
}
