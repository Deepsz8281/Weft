package dev.weft.loader.launch;

import dev.weft.loader.mod.ModDiscovery;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class SuspectedModsTest {
    @TempDir Path gameDir;

    @Test
    void namesEachModWithClassesInTheTraceOnceInTraceOrder() throws IOException {
        mod("a.jar", "alpha");
        mod("b.jar", "beta");
        mod("c.jar", "gamma");
        var mods = ModDiscovery.discover(gameDir, "26.1.2", "0.1.0", LaunchSide.CLIENT);
        var files = Map.of(
                "alpha", Set.of("alpha/Thing.class", "alpha/Other.class"),
                "beta", Set.of("beta/Hook.class"));
        Set<String> trace = new LinkedHashSet<>(List.of("net.minecraft.Tick", "beta.Hook", "alpha.Thing", "alpha.Other"));
        assertEquals("\n\t\tTest (beta 1.0.0, b.jar)\n\t\tTest (alpha 1.0.0, a.jar)",
                Entrypoints.suspectedMods(trace, mods, (mod, file) -> files.getOrDefault(mod.id(), Set.of()).contains(file)));
        assertEquals("None found", Entrypoints.suspectedMods(Set.of("net.minecraft.Tick"), mods, (mod, file) -> false));
    }

    @Test
    void neverThrowsOutsideTheGame() {
        assertTrue(Entrypoints.suspectedMods(SuspectedModsTest.class, new IllegalStateException()).startsWith("unavailable: "));
    }

    private void mod(String jar, String id) throws IOException {
        Path mods = Files.createDirectories(gameDir.resolve("mods"));
        try (var out = new JarOutputStream(Files.newOutputStream(mods.resolve(jar)))) {
            out.putNextEntry(new JarEntry("weft.mod.json"));
            out.write("""
                    {"schemaVersion":1, "id":"%s", "version":"1.0.0", "name":"Test", "environment":"*",
                     "entrypoints":{"main":[], "client":[], "server":[]}, "mixins":[], "depends":{}}
                    """.formatted(id).getBytes(StandardCharsets.UTF_8));
            out.closeEntry();
        }
    }
}
