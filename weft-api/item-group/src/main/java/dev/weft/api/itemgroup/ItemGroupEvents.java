package dev.weft.api.itemgroup;

import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/** Events for adding items to creative tabs such as {@code minecraft:ingredients}. */
public final class ItemGroupEvents {
    private static final ConcurrentHashMap<ResourceKey<CreativeModeTab>, Event<ModifyEntries>> EVENTS = new ConcurrentHashMap<>();

    private ItemGroupEvents() {}

    /** Returns the event for this tab. Register before opening the creative inventory. */
    public static Event<ModifyEntries> modifyEntries(ResourceKey<CreativeModeTab> tab) {
        return EVENTS.computeIfAbsent(Objects.requireNonNull(tab), key -> EventFactory.createArrayBacked(ModifyEntries.class,
                listeners -> (parameters, output) -> {
                    for (var listener : listeners) listener.modify(parameters, output);
                }));
    }

    /** Receives the current feature and registry context and an output for the tab's entries. */
    @FunctionalInterface public interface ModifyEntries {
        /** Adds entries after the tab's own generator. Do not add duplicate stacks to the same tab. */
        void modify(CreativeModeTab.ItemDisplayParameters parameters, ItemGroupEntries output);
    }
}
