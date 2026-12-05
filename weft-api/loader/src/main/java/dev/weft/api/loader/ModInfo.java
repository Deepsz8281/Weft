package dev.weft.api.loader;

import java.util.Map;
import java.util.Optional;

/**
 * Read-only metadata of an active mod, as declared in its {@code weft.mod.json}.
 *
 * @param id          the mod ID
 * @param version     the mod version
 * @param name        the display name
 * @param environment {@code *}, {@code client} or {@code server}
 * @param depends     required dependencies and their version constraints
 * @param bundledBy   ID of the mod that ships this one as a nested JAR, if any
 */
public record ModInfo(String id, String version, String name, String environment, Map<String, String> depends,
                      Optional<String> bundledBy) {
    public ModInfo {
        depends = Map.copyOf(depends);
    }
}
