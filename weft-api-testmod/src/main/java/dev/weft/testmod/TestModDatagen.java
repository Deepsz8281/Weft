package dev.weft.testmod;

import dev.weft.api.datagen.DataOutput;
import dev.weft.api.datagen.DatagenInitializer;
import dev.weft.api.loader.ModContext;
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

import java.util.List;

public final class TestModDatagen implements DatagenInitializer {
    @Override public void generate(DataOutput out) {
        var context = ModContext.current();
        if (!context.isDataGeneration() || context.phase() != ModContext.Phase.DATAGEN || !out.id("ruby").equals(context.id("ruby"))) {
            throw new IllegalStateException("Wrong datagen context: " + context.mod());
        }
        var ruby = TestMod.ruby;
        out.recipe("ruby", new ShapelessRecipe(new Recipe.CommonInfo(true),
                new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.MISC, ""), new ItemStackTemplate(ruby),
                List.of(Ingredient.of(Items.REDSTONE), Ingredient.of(Items.QUARTZ))));
        out.lootTable("ruby", LootTable.lootTable().withPool(LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(ruby))).build());
        out.itemTag("rubies", ruby);
        // The ruby model, item definition and English name come from ModItems.register.
        out.translation("en_us", "block.testmod.probe", "Weft Probe Block");
        out.translation("en_us", "entity.testmod.probe_marker", "Weft Probe Marker");
        out.translation("en_us", "itemGroup.testmod.weft_test", "Weft Test");
        out.translation("en_us", "key.category.testmod.controls", "Weft Test");
        out.translation("en_us", "key.testmod.ping", "Send Weft ping");
        out.translation("en_us", "hud.testmod.pong", "Weft pong!");
        out.translation("en_us", "screen.testmod.probe", "Weft Test Widget");
    }
}
