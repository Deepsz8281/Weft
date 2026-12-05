package dev.weft.api.loot;

import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;

/** Loot table hooks, run on a reload worker thread each time the server loads data packs. */
public final class LootTableEvents {
    /**
     * Fires for every loot table loaded from data packs (built-in and mod tables included), after parsing and
     * before validation. Add pools or replace the table through the editor; do not keep references to it.
     */
    public static final Event<Modify> MODIFY = EventFactory.createArrayBacked(Modify.class, listeners -> (key, editor) -> {
        for (var listener : listeners) listener.modify(key, editor);
    });

    private LootTableEvents() {}

    /** Edits one loot table. */
    @FunctionalInterface public interface Modify {
        /** Edits the table with this key, for example {@code BuiltInLootTables.SIMPLE_DUNGEON}. */
        void modify(ResourceKey<LootTable> key, LootTableEditor editor);
    }
}
