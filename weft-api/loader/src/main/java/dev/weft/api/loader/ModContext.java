package dev.weft.api.loader;

import dev.weft.loader.launch.Entrypoints;
import net.minecraft.resources.Identifier;

import java.nio.file.Path;

/**
 * The owner and environment of a Weft initializer. A captured context is immutable and can be
 * reused (for example, to create IDs), but does not extend the registry or entrypoint lifecycle.
 */
public final class ModContext {
    private final ModInfo mod;
    private final Path gameDir;
    private final Side side;
    private final Phase phase;
    private final boolean dataGeneration;

    private ModContext(ModInfo mod, Path gameDir, Side side, Phase phase, boolean dataGeneration) {
        this.mod = mod;
        this.gameDir = gameDir;
        this.side = side;
        this.phase = phase;
        this.dataGeneration = dataGeneration;
    }

    /**
     * Returns the owner of the Weft entrypoint being called synchronously on this thread. This is
     * available to native Weft initializers, including their constructors, but not Fabric initializers.
     *
     * @return the current initializer's context
     * @throws IllegalStateException when no Weft entrypoint is active on this thread
     */
    public static ModContext current() {
        var scope = Entrypoints.currentContext(ModContext.class);
        Phase phase = switch (scope.phase()) {
            case "main" -> Phase.MAIN;
            case "client" -> Phase.CLIENT;
            case "server" -> Phase.DEDICATED_SERVER;
            case "datagen" -> Phase.DATAGEN;
            default -> throw new IllegalStateException("Unknown Weft entrypoint phase: " + scope.phase());
        };
        return new ModContext(WeftLoader.info(scope.mod()), WeftLoader.getGameDir(),
                WeftLoader.isClient() ? Side.CLIENT : Side.DEDICATED_SERVER, phase, scope.dataGeneration());
    }

    /** Returns the owning mod's metadata. */
    public ModInfo mod() { return mod; }

    /** Returns the owning mod's ID. */
    public String modId() { return mod.id(); }

    /** Creates an identifier in the owning mod's namespace. */
    public Identifier id(String path) { return Identifier.fromNamespaceAndPath(mod.id(), path); }

    /** Returns the active game directory, or the isolated working directory during datagen. */
    public Path gameDir() { return gameDir; }

    /** Returns {@code <gameDir>/config/<modId>} without creating it. */
    public Path configDir() { return gameDir.resolve("config").resolve(mod.id()); }

    /** Returns the physical launch side. Single-player is physically a client. */
    public Side side() { return side; }

    /** Returns the initializer phase in which this context was captured. */
    public Phase phase() { return phase; }

    /** Returns whether this is a headless Weft datagen launch, including its common initializer pass. */
    public boolean isDataGeneration() { return dataGeneration; }

    /** Physical launch sides (not logical server threads). */
    public enum Side {
        /** A client launch, including its integrated server, or headless datagen. */
        CLIENT,
        /** A dedicated server launch. */
        DEDICATED_SERVER
    }

    /** The native Weft initializer being invoked. */
    public enum Phase {
        /** Common initialization, before the built-in registries freeze. */
        MAIN,
        /** The physical client's side initializer. */
        CLIENT,
        /** The dedicated server's side initializer. */
        DEDICATED_SERVER,
        /** A headless resource generator, after registry bootstrap. */
        DATAGEN
    }
}
