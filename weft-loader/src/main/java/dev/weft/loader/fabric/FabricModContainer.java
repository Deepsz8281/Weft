package dev.weft.loader.fabric;

import dev.weft.loader.WeftException;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.ModOrigin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

// Implements Fabric's deprecated ModContainer methods too, because older mods still call them.
@SuppressWarnings("deprecation")
final class FabricModContainer implements ModContainer {
    private final FabricLaunch launch;
    private final ModMetadata metadata;
    private final Origin origin;
    private final List<Path> codePaths;

    FabricModContainer(FabricLaunch launch, ModMetadata metadata, List<Path> codePaths, String parent, String nestedPath) {
        this.launch = launch;
        this.metadata = metadata;
        this.codePaths = List.copyOf(codePaths);
        origin = new Origin(!codePaths.isEmpty() ? (parent == null ? ModOrigin.Kind.PATH : ModOrigin.Kind.NESTED)
                : ModOrigin.Kind.UNKNOWN, this.codePaths, parent, nestedPath);
    }

    @Override public ModMetadata getMetadata() { return metadata; }
    @Override public ModOrigin getOrigin() { return origin; }
    @Override public Optional<ModContainer> getContainingMod() { return launch.container(origin.parent); }
    @Override public Collection<ModContainer> getContainedMods() { return launch.containedMods(metadata.getId()); }

    @Override
    public List<Path> getRootPaths() {
        try {
            return codePaths.isEmpty() ? List.of(launch.emptyRoot()) : launch.roots(codePaths);
        } catch (IOException e) {
            throw new WeftException("Cannot open resources for mod '" + metadata.getId() + "' at " + codePaths, e);
        }
    }

    @Override
    public Optional<Path> findPath(String path) {
        if (path.startsWith("/") || path.indexOf('\\') >= 0 || path.indexOf(':') >= 0
                || path.indexOf('\0') >= 0 || List.of(path.split("/")).contains("..")) return Optional.empty();
        return getRootPaths().stream().map(root -> root.resolve(path)).filter(Files::exists).findFirst();
    }

    @Override public Path getRootPath() { return getRootPaths().getFirst(); }
    @Override public Path getPath(String path) { return findPath(path).orElseGet(() -> getRootPath().resolve(path)); }

    private record Origin(Kind getKind, List<Path> paths, String parent, String nestedPath) implements ModOrigin {
        @Override public List<Path> getPaths() { require(Kind.PATH); return paths; }
        @Override public String getParentModId() { require(Kind.NESTED); return parent; }
        @Override public String getParentSubLocation() { require(Kind.NESTED); return nestedPath; }

        private void require(Kind kind) {
            if (getKind != kind) throw new UnsupportedOperationException("Mod origin is " + getKind + ", not " + kind);
        }
    }
}
