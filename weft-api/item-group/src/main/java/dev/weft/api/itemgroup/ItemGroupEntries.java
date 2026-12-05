package dev.weft.api.itemgroup;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/** The output of a creative-tab generator. Entries must have a stack size of one. */
@FunctionalInterface
public interface ItemGroupEntries {
    /** Adds a stack to this tab and the global creative search. */
    void accept(ItemStack stack);

    /** Adds the default one-item stack to this tab and the global creative search. */
    default void accept(ItemLike item) { accept(new ItemStack(item)); }
}
