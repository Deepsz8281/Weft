package dev.weft.impl.loot.mixin;

import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKeySet;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;
import java.util.Optional;

// VERIFY: javap -classpath "$server" -p -s net.minecraft.world.level.storage.loot.LootTable
@Mixin(value = LootTable.class, remap = false)
public interface LootTableAccess {
    @Accessor("paramSet") ContextKeySet weft$paramSet();
    @Accessor("randomSequence") Optional<Identifier> weft$randomSequence();
    @Accessor("pools") List<LootPool> weft$pools();
    @Accessor("functions") List<LootItemFunction> weft$functions();

    @Invoker("<init>")
    static LootTable weft$create(ContextKeySet paramSet, Optional<Identifier> randomSequence, List<LootPool> pools,
                                 List<LootItemFunction> functions) {
        throw new AssertionError("Mixin did not apply");
    }
}
