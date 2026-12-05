package dev.weft.impl.datagen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ResourceWriterTest {
    @TempDir Path directory;

    @BeforeAll static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test void emitsAllFiveResourceKindsWithOfficialPathsAndRoundTripsVanillaCodecs() throws Exception {
        var out = new ResourceWriter("demo", VanillaRegistries::createLookup);
        var ruby = Items.DIAMOND;
        out.recipe("ruby", new ShapelessRecipe(new Recipe.CommonInfo(true),
                new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.MISC, ""), new ItemStackTemplate(ruby),
                List.of(Ingredient.of(Items.REDSTONE), Ingredient.of(Items.QUARTZ))));
        out.lootTable("gem/ruby", LootTable.lootTable().withPool(LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(ruby))).build());
        out.itemTag("rubies", ruby);
        out.generatedItemModel("ruby", out.id("item/ruby"));
        out.translation("en_us", "item.demo.ruby", "Ruby");
        out.translation("en_us", "item.demo.other", "Other");
        assertEquals(6, out.write(directory));

        var ops = out.registries().createSerializationContext(JsonOps.INSTANCE);
        var recipe = read("data/demo/recipe/ruby.json");
        var loot = read("data/demo/loot_table/gem/ruby.json");
        assertInstanceOf(ShapelessRecipe.class, Recipe.CODEC.parse(ops, recipe).getOrThrow());
        assertNotNull(LootTable.DIRECT_CODEC.parse(ops, loot).getOrThrow());
        assertEquals(BuiltInRegistries.ITEM.getKey(ruby).toString(), recipe.getAsJsonObject("result").get("id").getAsString());
        assertEquals("minecraft:diamond", read("data/demo/tags/item/rubies.json").getAsJsonArray("values").get(0).getAsString());
        assertEquals("demo:item/ruby", read("assets/demo/models/item/ruby.json").getAsJsonObject("textures").get("layer0").getAsString());
        assertEquals("demo:item/ruby", read("assets/demo/items/ruby.json").getAsJsonObject("model").get("model").getAsString());
        var english = read("assets/demo/lang/en_us.json");
        assertEquals("Ruby", english.get("item.demo.ruby").getAsString());
        assertEquals(2, english.size());
        Path tag = directory.resolve("data/demo/tags/item/rubies.json");
        var oldTimestamp = Files.getLastModifiedTime(tag);
        assertEquals(6, out.write(directory));
        assertEquals(oldTimestamp, Files.getLastModifiedTime(tag));
    }

    @Test void rejectsDuplicatesAndUnsafePathsBeforeWriting() throws Exception {
        var out = new ResourceWriter("demo", VanillaRegistries::createLookup);
        var texture = out.id("item/ruby");
        assertThrows(IllegalArgumentException.class, () -> out.generatedItemModel("../ruby", texture));
        assertThrows(IllegalArgumentException.class, () -> out.generatedItemModel("more//ruby", texture));
        var wrong = TagKey.create(Registries.ITEM, Identifier.withDefaultNamespace("rubies"));
        assertThrows(IllegalArgumentException.class, () -> out.tag(wrong, false, TagEntry.element(texture)));
        out.generatedItemModel("ruby", texture);
        assertThrows(IllegalArgumentException.class, () -> out.generatedItemModel("ruby", texture));
        out.translation("en_us", "item.demo.ruby", "Ruby");
        assertThrows(IllegalArgumentException.class, () -> out.translation("en_us", "item.demo.ruby", "Other"));
        assertEquals(3, out.write(directory));
    }

    private JsonObject read(String relative) throws Exception {
        return JsonParser.parseString(Files.readString(directory.resolve(relative))).getAsJsonObject();
    }
}
