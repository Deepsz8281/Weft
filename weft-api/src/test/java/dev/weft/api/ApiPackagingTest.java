package dev.weft.api;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarFile;

import static org.junit.jupiter.api.Assertions.*;

class ApiPackagingTest {
    @Test
    void installsAsOneModWithAllModulesAndNoBundledRuntime() throws IOException {
        try (var jar = new JarFile(System.getProperty("weft.test.apiJar"))) {
            List<String> files = jar.stream().filter(entry -> !entry.isDirectory()).map(entry -> entry.getName()).toList();
            assertEquals(files.size(), new HashSet<>(files).size(), "duplicate JAR entries");
            assertEquals(List.of("weft.mod.json"), files.stream().filter(name -> name.endsWith("weft.mod.json")).toList());
            assertTrue(files.stream().filter(name -> name.endsWith(".class")).allMatch(name ->
                    name.startsWith("dev/weft/api/") || name.startsWith("dev/weft/impl/")), "bundled runtime classes");
            assertFalse(files.contains("dev/weft/api/ModInitializer.class"), "initializer belongs to weft-bootstrap");
            assertFalse(files.stream().anyMatch(name -> name.endsWith(".jar")), "nested JAR");

            var mod = json(jar, "weft.mod.json");
            assertEquals("weft-api", mod.get("id").getAsString());
            Set<String> configs = new HashSet<>();
            mod.getAsJsonArray("mixins").forEach(element -> assertTrue(configs.add(element.getAsString()), "duplicate config"));
            assertEquals(Set.of("event", "lifecycle", "registry", "resource-loader", "item-group", "command", "networking",
                            "interaction", "client", "player", "loot").stream().map(name -> "weft-api." + name + ".mixins.json").collect(java.util.stream.Collectors.toSet()),
                    configs);
            for (String name : configs) {
                var mixin = json(jar, name);
                assertTrue(mixin.get("required").getAsBoolean(), name);
                var prefix = mixin.get("package").getAsString().replace('.', '/') + "/";
                for (String side : List.of("mixins", "client", "server")) {
                    if (mixin.has(side)) mixin.getAsJsonArray(side).forEach(value ->
                            assertTrue(files.contains(prefix + value.getAsString().replace('.', '/') + ".class"), value.toString()));
                }
            }
            var entrypoints = mod.getAsJsonObject("entrypoints");
            assertEquals(8, entrypoints.getAsJsonArray("main").size());
            assertEquals(2, entrypoints.getAsJsonArray("client").size());
            assertTrue(entrypoints.getAsJsonArray("server").isEmpty());
            for (String phase : List.of("main", "client")) {
                entrypoints.getAsJsonArray(phase).forEach(value ->
                        assertTrue(files.contains(value.getAsString().replace('.', '/') + ".class"), value.toString()));
            }
            assertTrue(files.contains("dev/weft/api/networking/ClientPlayNetworking.class"), "missing client sources");
        }
    }

    private static JsonObject json(JarFile jar, String name) throws IOException {
        var entry = jar.getJarEntry(name);
        assertNotNull(entry, name);
        try (var reader = new InputStreamReader(jar.getInputStream(entry), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
