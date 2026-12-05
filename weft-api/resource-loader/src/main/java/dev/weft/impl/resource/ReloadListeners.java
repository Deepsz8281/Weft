package dev.weft.impl.resource;

import dev.weft.api.resource.ResourceManagerHelper.Listener;
import dev.weft.impl.event.StableOrder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class ReloadListeners {
    private static final ReloadListeners GLOBAL = new ReloadListeners();
    private final Map<PackType, Map<Identifier, Registration>> registrations = new EnumMap<>(PackType.class);

    public static void register(PackType type, Listener listener) { GLOBAL.add(type, listener); }

    public static List<PreparableReloadListener> append(PackType type, List<PreparableReloadListener> vanilla) {
        return GLOBAL.forReload(type, vanilla);
    }

    synchronized void add(PackType type, Listener listener) {
        var id = Objects.requireNonNull(listener.id(), "reload listener ID");
        var registration = new Registration(listener, List.copyOf(listener.dependencies()));
        if (registrations.computeIfAbsent(type, ignored -> new LinkedHashMap<>()).putIfAbsent(id, registration) != null) {
            throw new IllegalArgumentException("Duplicate " + type + " reload listener: " + id);
        }
    }

    synchronized List<PreparableReloadListener> forReload(PackType type, List<PreparableReloadListener> vanilla) {
        var entries = registrations.get(type);
        if (entries == null) return vanilla;
        try {
            var result = new ArrayList<>(vanilla);
            for (var id : StableOrder.sort(entries.keySet(), key -> entries.get(key).dependencies())) {
                result.add(entries.get(id).listener());
            }
            return List.copyOf(result);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Cannot order " + type + " reload listeners: " + e.getMessage(), e);
        }
    }

    private record Registration(Listener listener, List<Identifier> dependencies) {}
}
