package dev.weft.impl.resource;

import com.google.gson.JsonObject;
import dev.weft.loader.mod.FabricMetadata;
import dev.weft.loader.mod.ModMetadata;
import dev.weft.loader.mod.ModSource;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class ModPacksTest {
    @TempDir Path temp;

    @Test
    void discoversJarWithoutDirectoryEntriesOrMetadataAndKeepsItOnReload() throws IOException {
        Path jar = temp.resolve("example.jar");
        try (var out = new JarOutputStream(Files.newOutputStream(jar))) {
            out.putNextEntry(new JarEntry("data/probe/recipe/ruby.json"));
            out.write("recipe".getBytes(StandardCharsets.UTF_8));
            out.closeEntry();
        }

        var mods = List.of(metadata(false, jar));
        var client = repository(mods, PackType.CLIENT_RESOURCES);
        assertTrue(client.getAvailableIds().isEmpty());
        var server = repository(mods, PackType.SERVER_DATA);
        var pack = server.getPack("weft:probe");
        assertNotNull(pack);
        assertTrue(pack.isRequired());
        assertTrue(pack.isFixedPosition());
        assertTrue(ModPacks.required(pack));
        server.setSelected(List.of());
        assertEquals(List.of("weft:probe"), List.copyOf(server.getSelectedIds()));
        assertEquals(List.of("weft:probe"), ModPacks.includeRequired(server, List.of("not-installed")));
        assertEquals(List.of("weft:probe"), ModPacks.includeRequired(server, List.of("weft:probe")));
        try (var resources = pack.open()) {
            assertEquals("recipe", read(resources, PackType.SERVER_DATA, "recipe/ruby.json"));
        }
    }

    @Test
    void aggregatesSplitDevelopmentRootsIntoOneClientPack() throws IOException {
        Path common = temp.resolve("main");
        Path client = temp.resolve("client");
        Path classes = Files.createDirectory(temp.resolve("classes"));
        write(common.resolve("assets/probe/item/ruby.json"), "model");
        write(common.resolve("assets/probe/lang/en_us.json"), "fallback");
        write(client.resolve("assets/probe/lang/en_us.json"), "Ruby");
        write(client.resolve("assets/probe/lang/de_de.json"), "Rubin");

        var repository = repository(List.of(metadata(true, classes, common, client)), PackType.CLIENT_RESOURCES);
        assertEquals(List.of("weft:probe"), List.copyOf(repository.getAvailableIds()));
        try (var resources = repository.getPack("weft:probe").open()) {
            assertEquals("model", read(resources, PackType.CLIENT_RESOURCES, "item/ruby.json"));
            assertEquals("Ruby", read(resources, PackType.CLIENT_RESOURCES, "lang/en_us.json"));
            assertEquals("Rubin", read(resources, PackType.CLIENT_RESOURCES, "lang/de_de.json"));
        }
    }

    @Test
    void defersFabricPacksOnlyWhenFabricResourceLoaderIsActive() throws IOException {
        write(temp.resolve("data/probe/recipe/ruby.json"), "recipe");
        var nativeMod = metadata(false, temp);
        var fabricMod = fabricMetadata("fabric-probe", temp);
        var fabricResourceLoader = fabricMetadata("fabric-resource-loader-v1", temp);

        var without = repository(List.of(nativeMod, fabricMod), PackType.SERVER_DATA);
        assertEquals(Set.of("weft:probe", "weft:fabric-probe"), Set.copyOf(without.getAvailableIds()));
        var with = repository(List.of(nativeMod, fabricMod, fabricResourceLoader), PackType.SERVER_DATA);
        assertEquals(List.of("weft:probe"), List.copyOf(with.getAvailableIds()));
    }

    private static void write(Path file, String contents) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, contents);
    }

    private static String read(PackResources pack, PackType type, String path) throws IOException {
        var resource = pack.getResource(type, Identifier.fromNamespaceAndPath("probe", path));
        assertNotNull(resource, path);
        try (var input = resource.get()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static ModMetadata metadata(boolean development, Path... roots) {
        return new ModMetadata(new ModSource("test", List.of(roots), development),
                "probe", "1.0.0", "Probe", "*", Map.of(), List.of(), Map.of());
    }

    private static ModMetadata fabricMetadata(String id, Path root) {
        var fabric = new FabricMetadata(1, List.of(), List.of(), Map.of(), Map.of(), List.of(), "",
                List.of(), List.of(), Map.of(), List.of(), new TreeMap<>(), new JsonObject());
        return new ModMetadata(new ModSource("test", List.of(root), false), id, "1.0.0", id, "*",
                Map.of(), List.of(), Map.of(), Map.of(), Map.of(), null, List.of(), List.of(), null, null, fabric);
    }

    private static PackRepository repository(List<ModMetadata> mods, PackType type) {
        var repository = new PackRepository(out -> ModPacks.addPacks(mods, type, out));
        repository.reload();
        return repository;
    }
}
