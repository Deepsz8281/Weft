package dev.weft.loader.mod;

import dev.weft.loader.launch.LaunchSide;
import net.fabricmc.loader.api.metadata.ModDependency;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Normalized description of a Weft or Fabric mod.
 *
 * @param breaks         mods that must not be present in a matching version
 * @param recommends     mods that should be present in a matching version; only a warning when missing
 * @param accessWidener  optional resource path of an access widener inside the mod, or {@code null}
 * @param jars           nested JAR paths declared by the manifest (Jar-in-Jar)
 * @param libraries      extracted nested library JARs (without a mod manifest) that join the classpath
 * @param parent         id of the mod that bundled this one, or {@code null} for a top-level mod
 */
public record ModMetadata(ModSource source, String id, String version, String name, String environment,
                          Map<String, List<String>> entrypoints, List<String> mixins, Map<String, String> depends,
                          Map<String, String> breaks, Map<String, String> recommends, String accessWidener,
                          List<String> jars, List<Path> libraries, String parent, String nestedPath, FabricMetadata fabric) {
    public ModMetadata {
        depends = Map.copyOf(depends);
        breaks = Map.copyOf(breaks);
        recommends = Map.copyOf(recommends);
        jars = List.copyOf(jars);
        libraries = List.copyOf(libraries);
    }

    public ModMetadata(ModSource source, String id, String version, String name, String environment,
                       Map<String, List<String>> entrypoints, List<String> mixins, Map<String, String> depends,
                       Map<String, String> breaks, Map<String, String> recommends, String accessWidener,
                       List<String> jars, List<Path> libraries, String parent) {
        this(source, id, version, name, environment, entrypoints, mixins, depends, breaks, recommends,
                accessWidener, jars, libraries, parent, null, null);
    }

    public ModMetadata(ModSource source, String id, String version, String name, String environment,
                       Map<String, List<String>> entrypoints, List<String> mixins, Map<String, String> depends) {
        this(source, id, version, name, environment, entrypoints, mixins, depends, Map.of(), Map.of(), null,
                List.of(), List.of(), null);
    }

    ModMetadata withNested(List<Path> nestedLibraries, String parentId, String path) {
        return new ModMetadata(source, id, version, name, environment, entrypoints, mixins, depends, breaks,
                recommends, accessWidener, jars, nestedLibraries, parentId, path, fabric);
    }

    boolean loadsOn(LaunchSide side) {
        return environment.equals("*") || environment.equals(side.id());
    }

    public List<String> mixins(LaunchSide side) {
        if (fabric == null) {
            return mixins;
        }
        return fabric.mixins().stream()
                .filter(config -> config.environment().equals("*") || config.environment().equals(side.id()))
                .map(FabricMetadata.MixinConfig::path).toList();
    }

    public List<String> provides() {
        return fabric == null ? List.of() : fabric.provides();
    }

    public List<ModRequirement> requirements() {
        if (fabric != null) {
            return fabric.requirements();
        }
        var result = new ArrayList<ModRequirement>();
        depends.forEach((id, range) -> result.add(ModRequirement.weft(ModDependency.Kind.DEPENDS, id, range)));
        breaks.forEach((id, range) -> result.add(ModRequirement.weft(ModDependency.Kind.BREAKS, id, range)));
        recommends.forEach((id, range) -> result.add(ModRequirement.weft(ModDependency.Kind.RECOMMENDS, id, range)));
        return List.copyOf(result);
    }

    /** Every path that should join the game class loader for this mod. */
    public List<Path> classpath() {
        if (libraries.isEmpty()) {
            return source.roots();
        }
        var all = new java.util.ArrayList<>(source.roots());
        all.addAll(libraries);
        return List.copyOf(all);
    }
}
