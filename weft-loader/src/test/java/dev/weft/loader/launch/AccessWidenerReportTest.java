package dev.weft.loader.launch;

import dev.weft.loader.WeftException;
import dev.weft.loader.mod.ModDiscovery;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class AccessWidenerReportTest {
    @TempDir Path gameDir;

    @Test
    void reportsEveryBrokenAccessWidenerAsALaunchError() throws IOException {
        mod("a.jar", "alpha", Map.of("alpha.accesswidener", "not an access widener\n"));
        mod("b.jar", "beta", Map.of());
        var mods = ModDiscovery.discover(gameDir, "26.1.2", "0.1.0", LaunchSide.CLIENT);
        String error = assertThrows(WeftException.class, () -> WeftLauncher.accessWideners(mods)).getMessage();
        assertTrue(error.startsWith("2 access widener problems:\n - "), error);
        assertTrue(error.contains("Mod 'alpha' (a.jar!/alpha.accesswidener):1:"), error);
        assertTrue(error.contains("b.jar: access widener 'beta.accesswidener' does not exist"), error);
    }

    private void mod(String jar, String id, Map<String, String> extra) throws IOException {
        var files = new LinkedHashMap<String, String>(extra);
        files.put("weft.mod.json", """
                {"schemaVersion":1, "id":"%s", "version":"1.0.0", "name":"Test", "environment":"*",
                 "entrypoints":{"main":[], "client":[], "server":[]}, "mixins":[], "depends":{},
                 "accessWidener":"%s.accesswidener"}
                """.formatted(id, id));
        Path mods = Files.createDirectories(gameDir.resolve("mods"));
        try (var out = new JarOutputStream(Files.newOutputStream(mods.resolve(jar)))) {
            for (var file : files.entrySet()) {
                out.putNextEntry(new JarEntry(file.getKey()));
                out.write(file.getValue().getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
    }
}
