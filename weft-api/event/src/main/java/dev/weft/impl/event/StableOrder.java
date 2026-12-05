package dev.weft.impl.event;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.Function;

/** Internal stable topological sort shared by phases and reload listeners. */
public final class StableOrder {
    private StableOrder() {}

    public static <K> List<K> sort(Collection<K> keys, Function<K, ? extends Collection<K>> dependencies) {
        List<K> insertionOrder = List.copyOf(keys);
        Map<K, Integer> indexes = new HashMap<>();
        List<List<Integer>> outgoing = new ArrayList<>();
        for (int i = 0; i < insertionOrder.size(); i++) {
            indexes.put(insertionOrder.get(i), i);
            outgoing.add(new ArrayList<>());
        }
        int[] indegree = new int[insertionOrder.size()];
        var ready = new PriorityQueue<Integer>();
        for (int i = 0; i < insertionOrder.size(); i++) {
            K key = insertionOrder.get(i);
            for (K dependency : dependencies.apply(key)) {
                Integer index = indexes.get(dependency);
                if (index == null) {
                    throw new IllegalArgumentException(key + " requires missing entry " + dependency);
                }
                outgoing.get(index).add(i);
                indegree[i]++;
            }
            if (indegree[i] == 0) ready.add(i);
        }
        List<K> result = new ArrayList<>();
        while (!ready.isEmpty()) {
            int i = ready.remove();
            result.add(insertionOrder.get(i));
            for (int next : outgoing.get(i)) {
                if (--indegree[next] == 0) ready.add(next);
            }
        }
        if (result.size() != insertionOrder.size()) {
            var blocked = new ArrayList<K>();
            for (int i = 0; i < indegree.length; i++) {
                if (indegree[i] != 0) blocked.add(insertionOrder.get(i));
            }
            throw new IllegalArgumentException("Ordering cycle blocks " + blocked);
        }
        return List.copyOf(result);
    }
}
