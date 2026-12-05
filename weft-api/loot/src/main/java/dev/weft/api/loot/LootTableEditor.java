package dev.weft.api.loot;

import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;

/** Changes to one loot table, applied after every listener ran. */
public interface LootTableEditor {
    /** The table as currently edited: the data-pack table, or the last replacement. Added pools are not included. */
    LootTable table();

    /** Appends a pool. */
    LootTableEditor addPool(LootPool pool);

    /** Appends a pool. */
    default LootTableEditor addPool(LootPool.Builder pool) {
        return addPool(pool.build());
    }

    /** Replaces the whole table; pools added so far are kept and appended to the replacement. */
    LootTableEditor replace(LootTable table);
}
