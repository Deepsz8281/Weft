package dev.weft.impl.resource;

import dev.weft.loader.WeftException;
import dev.weft.loader.launch.Entrypoints;
import dev.weft.loader.mod.ModMetadata;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.CompositePackResources;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.jar.JarFile;

public final class ModPacks {
    private static final String PREFIX = "weft:";
    private static final PackSelectionConfig REQUIRED = new PackSelectionConfig(true, Pack.Position.BOTTOM, true);
    private static final PackSource SOURCE = PackSource.create(PackSource.NO_DECORATION, false);
    private static List<ModMetadata> mods;

    private ModPacks() {}

    public static void initialize() { mods = Entrypoints.activeMods(ModPacks.class); }

    public static boolean required(Pack pack) { return pack != null && pack.getPackSource() == SOURCE; }

    public static void addPacks(PackType type, Consumer<Pack> output) {
        addPacks(mods, type, output);
    }

    static void addPacks(List<ModMetadata> activeMods, PackType type, Consumer<Pack> output) {
        boolean fabricOwnsPacks = ResourceMixinPlugin.fabricOwnsPacks(activeMods);
        for (var mod : activeMods) {
            // Let Fabric preserve its pack ordering, overlays and IDs when its resource loader is present.
            if (fabricOwnsPacks && mod.fabric() != null) continue;
            var roots = mod.source().roots().stream().filter(root -> hasResources(root, type)).toList();
            if (roots.isEmpty()) continue;
            var title = Component.literal(mod.name());
            var location = new PackLocationInfo(PREFIX + mod.id(), title, SOURCE, Optional.empty());
            // These are mod roots, not user-selected zip packs. No pack.mcmeta is required.
            var metadata = new Pack.Metadata(title, PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of());
            output.accept(new Pack(location, new Roots(roots), metadata, REQUIRED));
        }
    }

    public static Collection<String> includeRequired(PackRepository repository, Collection<String> requested) {
        List<Pack> selected = new ArrayList<>();
        for (String id : requested) {
            Pack pack = repository.getPack(id);
            if (pack != null) selected.add(pack);
        }
        for (Pack pack : repository.getAvailablePacks()) {
            if (required(pack) && !selected.contains(pack)) {
                pack.getDefaultPosition().insert(selected, pack, Pack::selectionConfig, false);
            }
        }
        return selected.stream().map(Pack::getId).toList();
    }

    static boolean hasResources(Path root, PackType type) {
        String directory = type.getDirectory();
        if (Files.isDirectory(root)) return Files.isDirectory(root.resolve(directory));
        String prefix = directory + "/";
        try (var jar = new JarFile(root.toFile(), false)) {
            // Some ZIP writers omit explicit directory entries.
            return jar.stream().anyMatch(entry -> !entry.isDirectory() && entry.getName().startsWith(prefix));
        } catch (IOException e) {
            throw new WeftException("Cannot scan resources in mod JAR " + root, e);
        }
    }

    private record Roots(List<Path> paths) implements Pack.ResourcesSupplier {
        @Override public PackResources openPrimary(PackLocationInfo location) { return open(location, paths.getFirst()); }

        @Override public PackResources openFull(PackLocationInfo location, Pack.Metadata metadata) {
            var first = openPrimary(location);
            if (paths.size() == 1) return first;
            return new CompositePackResources(first, paths.stream().skip(1).map(path -> open(location, path)).toList());
        }

        private static PackResources open(PackLocationInfo location, Path path) {
            return Files.isDirectory(path) ? new PathPackResources(location, path)
                    : new FilePackResources.FileResourcesSupplier(path).openPrimary(location);
        }
    }
}
