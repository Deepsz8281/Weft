package dev.weft.impl.itemgroup;

import dev.weft.api.itemgroup.ItemGroupEvents;
import dev.weft.impl.registry.RegistryBootstrap;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Supplier;

public final class CustomTabs {
    private static final int COLUMNS = 7;
    private static final int PAGE_SIZE = 2 * COLUMNS;
    private static final Map<ResourceKey<CreativeModeTab>, Integer> PAGES = new LinkedHashMap<>();
    private static final Map<ResourceKey<CreativeModeTab>, ItemGroupEvents.ModifyEntries> GENERATORS = new LinkedHashMap<>();

    private CustomTabs() {}

    public static CreativeModeTab register(String modId, String path, Component title, Supplier<ItemStack> icon,
                                            ItemGroupEvents.ModifyEntries entries) {
        var registry = BuiltInRegistries.CREATIVE_MODE_TAB;
        var id = RegistryBootstrap.check(registry, modId, path);
        var key = ResourceKey.create(Registries.CREATIVE_MODE_TAB, id);
        int index = PAGES.size();
        int slot = index % PAGE_SIZE;
        var row = slot < COLUMNS ? CreativeModeTab.Row.TOP : CreativeModeTab.Row.BOTTOM;
        var tab = Registry.register(registry, key, CreativeModeTab.builder(row, slot % COLUMNS).title(title).icon(icon).build());
        PAGES.put(key, 1 + index / PAGE_SIZE);
        GENERATORS.put(key, entries);
        return tab;
    }

    public static ItemGroupEvents.ModifyEntries generator(ResourceKey<CreativeModeTab> key) { return GENERATORS.get(key); }

    public static int page(ResourceKey<CreativeModeTab> key) { return PAGES.getOrDefault(key, 0); }

    public static int page(CreativeModeTab tab) {
        if (tab == null) return 0;
        return BuiltInRegistries.CREATIVE_MODE_TAB.getResourceKey(tab).map(CustomTabs::page).orElse(0);
    }

    public static List<Integer> visiblePages(List<CreativeModeTab> tabs) {
        var pages = new TreeSet<Integer>();
        pages.add(0);
        for (var tab : tabs) pages.add(page(tab));
        return List.copyOf(pages);
    }
}
