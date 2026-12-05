package dev.weft.loader.mod;

import dev.weft.loader.WeftException;
import dev.weft.loader.WeftLog;
import dev.weft.loader.launch.LaunchSide;
import net.fabricmc.loader.api.metadata.ModDependency.Kind;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Resolves both manifest formats against the same set of actual mods, aliases and platform IDs. */
final class ModResolver {
    private static final int MAX_COMBINATIONS = 4096;

    private ModResolver() {}

    static List<ModMetadata> resolve(List<Candidate> roots, Map<String, String> builtins, LaunchSide side,
                                     Map<String, String> otherSide) {
        var alternatives = new LinkedHashMap<String, List<Candidate>>();
        var queue = new ArrayDeque<>(roots);
        while (!queue.isEmpty()) {
            Candidate next = queue.removeFirst();
            if (next.mod().parent() != null) {
                alternatives.computeIfAbsent(next.mod().id(), ignored -> new ArrayList<>()).add(next);
            }
            queue.addAll(next.children());
        }
        var index = new LinkedHashMap<String, Candidate>();
        var choices = new ArrayList<List<Candidate>>();
        for (var entry : alternatives.entrySet()) {
            var candidates = entry.getValue();
            boolean fabric = candidates.stream().anyMatch(candidate -> candidate.mod().fabric() != null);
            candidates.sort((left, right) -> compare(right.mod().version(), left.mod().version(), fabric));
            index.put(entry.getKey(), candidates.getFirst());
            if (candidates.size() > 1) choices.add(candidates);
        }

        var choice = new int[choices.size()];
        WeftException firstFailure = null;
        for (int attempt = 0; attempt < MAX_COMBINATIONS; attempt++) {
            for (int i = 0; i < choices.size(); i++) {
                Candidate selected = choices.get(i).get(choice[i]);
                index.put(selected.mod().id(), selected);
            }
            try {
                List<ModMetadata> mods = reachable(roots, index);
                var providers = providers(mods, builtins);
                validate(mods, providers, side, otherSide);
                warn(mods, providers);
                return DependencyOrder.sort(mods, providers);
            } catch (WeftException e) {
                if (firstFailure == null) firstFailure = e;
                if (!advance(choices, choice)) throw firstFailure;
            }
        }
        throw new WeftException("Too many combinations of bundled mods; install compatible versions as top-level JARs. "
                + firstFailure.getMessage(), firstFailure);
    }

    private static int compare(String left, String right, boolean fabric) {
        return fabric ? ModRequirement.parseVersion(left).compareTo(ModRequirement.parseVersion(right))
                : VersionConstraint.compareVersions(left, right);
    }

    private static boolean advance(List<List<Candidate>> choices, int[] positions) {
        for (int i = positions.length - 1; i >= 0; i--) {
            if (++positions[i] < choices.get(i).size()) return true;
            positions[i] = 0;
        }
        return false;
    }

    private static List<ModMetadata> reachable(List<Candidate> roots, Map<String, Candidate> selected) {
        var mods = new LinkedHashMap<String, ModMetadata>();
        var seenChildren = new LinkedHashMap<String, ModMetadata>();
        var queue = new ArrayDeque<Candidate>();
        for (Candidate root : roots) {
            if (root.mod().parent() == null || selected.get(root.mod().id()) == root) queue.add(root);
        }
        while (!queue.isEmpty()) {
            Candidate next = queue.removeFirst();
            mods.put(next.mod().id(), next.mod());
            for (Candidate child : next.children()) {
                String id = child.mod().id();
                seenChildren.putIfAbsent(id, child.mod());
                if (selected.get(id) == child) queue.addLast(child);
            }
        }
        seenChildren.forEach((id, mod) -> {
            if (!mods.containsKey(id)) {
                throw ModDiscovery.invalid(mod.source().label(), "selected copy of bundled mod '" + id + "' is not reachable");
            }
        });
        return List.copyOf(mods.values());
    }

    private static Map<String, Provider> providers(List<ModMetadata> mods, Map<String, String> builtins) {
        var providers = new LinkedHashMap<String, Provider>();
        builtins.forEach((id, version) -> providers.put(id, new Provider(id, version, "Weft platform")));
        for (ModMetadata mod : mods) {
            providers.put(mod.id(), new Provider(mod.id(), mod.version(), mod.source().label()));
        }
        for (ModMetadata mod : mods) {
            for (String alias : mod.provides()) {
                var previous = providers.putIfAbsent(alias, providers.get(mod.id()));
                if (previous != null && !previous.id().equals(mod.id())) {
                    throw ModDiscovery.invalid(mod.source().label(), "mod '" + mod.id() + "' provides ID '" + alias
                            + "', already provided by '" + previous.id() + "' (" + previous.source() + "); remove one provider");
                }
            }
        }
        return providers;
    }

    /** Reports every unmet {@code depends} and matched {@code breaks} at once, so one launch shows all problems. */
    private static void validate(List<ModMetadata> mods, Map<String, Provider> providers, LaunchSide side,
                                 Map<String, String> otherSide) {
        var problems = new ArrayList<String>();
        for (ModMetadata mod : mods) {
            for (ModRequirement requirement : mod.requirements()) {
                var provider = providers.get(requirement.id());
                boolean matches = provider != null && requirement.matches(provider.version());
                String wanted = requirement.id() + " " + requirement.expression();
                if (requirement.kind() == Kind.DEPENDS && !matches) {
                    String found = provider != null ? "found " + provider.version()
                            : "not present on the " + side.id()
                            + (otherSide.containsKey(requirement.id()) ? "; " + otherSide.get(requirement.id())
                            : similar(requirement.id(), providers.keySet()));
                    problems.add(mod.source().label() + ": mod '" + mod.id() + "' requires " + wanted + " (" + found + ")"
                            + hint(requirement.id(), provider, providers));
                }
                if (requirement.kind() == Kind.BREAKS && matches) {
                    problems.add(mod.source().label() + ": mod '" + mod.id() + "' is incompatible with " + wanted
                            + " (found " + provider.version() + "); remove one of them");
                }
            }
        }
        ModDiscovery.throwIfAny(problems, "mod dependency problems");
    }

    /** Names an installed ID within two edits of a missing one, which usually means a typo in a manifest. */
    static String similar(String missing, java.util.Collection<String> installed) {
        if (missing.length() < 4) {
            return "";
        }
        String best = null;
        int bestDistance = 3;
        for (String id : installed) {
            int distance = distance(missing, id, bestDistance);
            if (distance < bestDistance) {
                best = id;
                bestDistance = distance;
            }
        }
        return best == null ? "" : "; did you mean '" + best + "'?";
    }

    /** Levenshtein distance, or {@code limit} once it reaches {@code limit}. */
    private static int distance(String a, String b, int limit) {
        if (Math.abs(a.length() - b.length()) >= limit) {
            return limit;
        }
        int[] previous = new int[b.length() + 1];
        int[] current = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) previous[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            current[0] = i;
            int rowMin = current[0];
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
                rowMin = Math.min(rowMin, current[j]);
            }
            if (rowMin >= limit) {
                return limit;
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return Math.min(previous[b.length()], limit);
    }

    /** What a player can do about an unmet dependency on a well-known ID; empty when there is no general advice. */
    static String hint(String id, Provider provider, Map<String, Provider> providers) {
        var minecraft = providers.get("minecraft");
        String game = minecraft == null ? "this Minecraft version" : "Minecraft " + minecraft.version();
        return switch (id) {
            case "minecraft" -> "; this mod is made for a different Minecraft version, get the build for " + game;
            case "java" -> "; start the game with a newer Java runtime";
            case "weft" -> "; install the Weft loader version this mod asks for in the launcher profile";
            case "fabric-api", "fabric" -> provider == null
                    ? "; install Fabric API for " + game + " in the mods folder"
                    : "; update Fabric API to a version for " + game;
            case "weft-api" -> provider == null
                    ? "; install the Weft API JAR in the mods folder"
                    : "; install the Weft API version this mod asks for";
            default -> "";
        };
    }

    private static void warn(List<ModMetadata> mods, Map<String, Provider> providers) {
        for (ModMetadata mod : mods) {
            for (ModRequirement requirement : mod.requirements()) {
                var provider = providers.get(requirement.id());
                boolean matches = provider != null && requirement.matches(provider.version());
                String wanted = requirement.id() + " " + requirement.expression();
                if (requirement.kind() == Kind.RECOMMENDS && !matches) {
                    WeftLog.warn("Mod '" + mod.id() + "' recommends " + wanted
                            + " (" + (provider == null ? "not installed" : "found " + provider.version()) + ")");
                }
                if (requirement.kind() == Kind.CONFLICTS && matches) {
                    WeftLog.warn("Mod '" + mod.id() + "' conflicts with " + wanted + " (found " + provider.version() + ")");
                }
            }
        }
    }

    record Candidate(ModMetadata mod, List<Candidate> children) {}

    record Provider(String id, String version, String source) {}
}
