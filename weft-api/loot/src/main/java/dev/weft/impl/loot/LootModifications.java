package dev.weft.impl.loot;

import dev.weft.api.loot.LootTableEditor;
import dev.weft.api.loot.LootTableEvents;
import dev.weft.impl.loot.mixin.LootTableAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class LootModifications {
    private LootModifications() {}

    @SuppressWarnings("unchecked")
    public static void apply(Map<Identifier, ?> loaded) {
        var tables = (Map<Identifier, Object>) loaded;
        for (var entry : tables.entrySet()) {
            if (entry.getValue() instanceof LootTable table) {
                entry.setValue(modify(ResourceKey.create(Registries.LOOT_TABLE, entry.getKey()), table));
            }
        }
    }

    static LootTable modify(ResourceKey<LootTable> key, LootTable original) {
        var editor = new Editor(original);
        LootTableEvents.MODIFY.invoker().modify(key, editor);
        if (editor.added.isEmpty()) {
            return editor.table;
        }
        var access = (LootTableAccess) editor.table;
        var pools = new ArrayList<>(access.weft$pools());
        pools.addAll(editor.added);
        return LootTableAccess.weft$create(access.weft$paramSet(), access.weft$randomSequence(), List.copyOf(pools),
                access.weft$functions());
    }

    private static final class Editor implements LootTableEditor {
        private LootTable table;
        private final List<LootPool> added = new ArrayList<>();

        private Editor(LootTable table) {
            this.table = table;
        }

        @Override public LootTable table() { return table; }

        @Override public LootTableEditor addPool(LootPool pool) {
            added.add(java.util.Objects.requireNonNull(pool, "pool"));
            return this;
        }

        @Override public LootTableEditor replace(LootTable replacement) {
            table = java.util.Objects.requireNonNull(replacement, "table");
            return this;
        }
    }
}
