package dev.weft.api.loader;

import dev.weft.loader.launch.Entrypoints;
import dev.weft.loader.launch.LaunchSide;
import dev.weft.loader.mod.ModMetadata;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Information about the running Weft launch.
 *
 * <p>Only mods active on this physical side are visible: a {@code server}-only mod is not loaded on the
 * client and is therefore not reported there.
 */
public final class WeftLoader {
    private static volatile Map<String, ModInfo> mods;

    private WeftLoader() {}

    /** Returns whether a mod with this ID is active. {@code minecraft} and {@code weft} are always loaded. */
    public static boolean isModLoaded(String id) {
        return id.equals("minecraft") || id.equals("weft") || mods().containsKey(id);
    }

    /** Returns an active mod's metadata. */
    public static Optional<ModInfo> getMod(String id) {
        return Optional.ofNullable(mods().get(id));
    }

    /** Returns every active mod in initialization order (dependencies first). */
    public static List<ModInfo> getMods() {
        return List.copyOf(mods().values());
    }

    /** Returns whether this is a physical client (including single-player's integrated server). */
    public static boolean isClient() {
        return Entrypoints.side(WeftLoader.class) == LaunchSide.CLIENT;
    }

    /** Returns whether this is a dedicated server. */
    public static boolean isDedicatedServer() {
        return !isClient();
    }

    /** The game directory: {@code --gameDir} on the client, the working directory on a dedicated server. */
    public static Path getGameDir() {
        return Entrypoints.gameDirectory(WeftLoader.class);
    }

    /** {@code <gameDir>/config}, created on first use. Store each mod's files under its own ID. */
    public static Path getConfigDir() {
        Path config = getGameDir().resolve("config");
        try {
            return Files.createDirectories(config);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create " + config, e);
        }
    }

    private static Map<String, ModInfo> mods() {
        var result = mods;
        if (result == null) {
            var collected = new LinkedHashMap<String, ModInfo>();
            for (ModMetadata mod : Entrypoints.activeMods(WeftLoader.class)) {
                collected.put(mod.id(), info(mod));
            }
            result = mods = java.util.Collections.unmodifiableMap(collected);
        }
        return result;
    }

    static ModInfo info(ModMetadata mod) {
        return new ModInfo(mod.id(), mod.version(), mod.name(), mod.environment(), mod.depends(), Optional.ofNullable(mod.parent()));
    }
}
