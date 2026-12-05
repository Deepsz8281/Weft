package dev.weft.loader.mod;

import dev.weft.loader.WeftLog;
import net.fabricmc.loader.api.metadata.ModDependency.Kind;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Orders active mods so that each mod's {@code depends} (and installed {@code recommends}) come first.
 * Independent mods keep their discovery order. A dependency cycle is reported as a warning and its
 * members keep discovery order relative to each other.
 */
final class DependencyOrder {
    private DependencyOrder() {}

    static List<ModMetadata> sort(List<ModMetadata> mods, Map<String, ModResolver.Provider> providers) {
        var index = new HashMap<String, Integer>();
        for (int i = 0; i < mods.size(); i++) {
            index.put(mods.get(i).id(), i);
        }
        var dependents = new ArrayList<List<Integer>>();
        int[] pending = new int[mods.size()];
        for (int i = 0; i < mods.size(); i++) {
            dependents.add(new ArrayList<>());
        }
        for (int i = 0; i < mods.size(); i++) {
            ModMetadata mod = mods.get(i);
            Set<String> before = new LinkedHashSet<>();
            for (ModRequirement requirement : mod.requirements()) {
                var provider = providers.get(requirement.id());
                if (provider != null && (requirement.kind() == Kind.DEPENDS
                        || requirement.kind() == Kind.RECOMMENDS && (mod.fabric() == null || requirement.matches(provider.version())))) {
                    before.add(provider.id());
                }
            }
            for (String dependency : before) {
                Integer target = index.get(dependency);
                if (target != null && target != i) {
                    dependents.get(target).add(i);
                    pending[i]++;
                }
            }
        }
        var ready = new PriorityQueue<Integer>();
        for (int i = 0; i < mods.size(); i++) {
            if (pending[i] == 0) {
                ready.add(i);
            }
        }
        var ordered = new ArrayList<ModMetadata>(mods.size());
        boolean[] placed = new boolean[mods.size()];
        while (ordered.size() < mods.size()) {
            if (ready.isEmpty()) {
                // Cycle: release the earliest remaining mod and keep going.
                var cycle = new ArrayList<String>();
                int first = -1;
                for (int i = 0; i < mods.size(); i++) {
                    if (!placed[i]) {
                        cycle.add(mods.get(i).id());
                        first = first < 0 ? i : first;
                    }
                }
                WeftLog.warn("Dependency cycle between " + cycle + "; initializing " + mods.get(first).id() + " first");
                pending[first] = 0;
                ready.add(first);
            }
            int next = ready.poll();
            if (placed[next]) {
                continue;
            }
            placed[next] = true;
            ordered.add(mods.get(next));
            for (int dependent : dependents.get(next)) {
                if (!placed[dependent] && --pending[dependent] == 0) {
                    ready.add(dependent);
                }
            }
        }
        return List.copyOf(ordered);
    }

}
