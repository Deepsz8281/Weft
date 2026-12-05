package dev.weft.impl.event;

import dev.weft.api.event.Event;
import dev.weft.api.event.ListenerHandle;
import net.minecraft.resources.Identifier;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

public final class ArrayBackedEvent<T> implements Event<T> {
    private final Class<T> listenerType;
    private final Function<T[], T> factory;
    private Map<Identifier, List<Registration<T>>> phases = new LinkedHashMap<>();
    private Map<Identifier, Set<Identifier>> dependencies = new LinkedHashMap<>();
    private volatile T invoker;

    public ArrayBackedEvent(Class<T> listenerType, Function<T[], T> factory) {
        this.listenerType = Objects.requireNonNull(listenerType);
        this.factory = Objects.requireNonNull(factory);
        phases.put(DEFAULT_PHASE, List.of());
        invoker = build(phases, dependencies);
    }

    @Override public T invoker() { return invoker; }

    @Override
    public void register(Identifier phase, T listener) {
        add(phase, 0, listener);
    }

    @Override
    public ListenerHandle listen(Identifier phase, int priority, T listener) {
        var registration = add(phase, priority, listener);
        return () -> remove(phase, registration);
    }

    private synchronized Registration<T> add(Identifier phase, int priority, T listener) {
        Objects.requireNonNull(phase, "phase");
        listenerType.cast(Objects.requireNonNull(listener, "listener"));
        var listeners = new ArrayList<>(phases.getOrDefault(phase, List.of()));
        var added = new Registration<>(priority, listener);
        int index = listeners.size();
        while (index > 0 && listeners.get(index - 1).priority() < priority) index--;
        listeners.add(index, added);
        replace(phase, listeners);
        return added;
    }

    private synchronized void remove(Identifier phase, Registration<T> registration) {
        var listeners = new ArrayList<>(phases.get(phase));
        if (listeners.removeIf(entry -> entry == registration)) replace(phase, listeners);
    }

    private void replace(Identifier phase, List<Registration<T>> listeners) {
        var next = new LinkedHashMap<>(phases);
        next.put(phase, listeners);
        T snapshot = build(next, dependencies);
        phases = next;
        invoker = snapshot;
    }

    @Override
    public synchronized void addPhaseOrdering(Identifier before, Identifier after) {
        Objects.requireNonNull(before, "before");
        Objects.requireNonNull(after, "after");
        var incoming = new LinkedHashSet<>(dependencies.getOrDefault(after, Set.of()));
        if (!incoming.add(before)) return;
        var nextEdges = new LinkedHashMap<>(dependencies);
        nextEdges.put(after, incoming);
        var next = new LinkedHashMap<>(phases);
        next.putIfAbsent(before, List.of());
        next.putIfAbsent(after, List.of());
        T snapshot = build(next, nextEdges);
        phases = next;
        dependencies = nextEdges;
        invoker = snapshot;
    }

    @SuppressWarnings("unchecked")
    private T build(Map<Identifier, List<Registration<T>>> listeners, Map<Identifier, Set<Identifier>> edges) {
        var order = StableOrder.sort(listeners.keySet(), phase -> edges.getOrDefault(phase, Set.of()));
        int count = listeners.values().stream().mapToInt(List::size).sum();
        T[] array = (T[]) Array.newInstance(listenerType, count);
        int i = 0;
        for (var phase : order) {
            for (var listener : listeners.get(phase)) array[i++] = listener.callback();
        }
        return Objects.requireNonNull(factory.apply(array), "invoker");
    }

    private record Registration<T>(int priority, T callback) {}
}
