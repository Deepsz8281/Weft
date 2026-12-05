package dev.weft.impl.itemgroup;

import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Declarations captured by the common item bootstrap in a headless datagen launch. */
public final class ItemAssets {
    private static final List<Entry> ITEMS = new ArrayList<>();

    private ItemAssets() {}

    public static void declare(Identifier id, String translationKey, String englishName) {
        ITEMS.add(new Entry(id, translationKey, englishName));
    }

    public static List<Entry> forMod(String modId) {
        return ITEMS.stream().filter(item -> item.id().getNamespace().equals(modId)).toList();
    }

    public record Entry(Identifier id, String translationKey, String englishName) {}
}
