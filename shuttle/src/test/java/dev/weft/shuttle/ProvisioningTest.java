package dev.weft.shuttle;

import org.gradle.api.logging.Logging;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class ProvisioningTest {
    @TempDir Path root;

    @Test
    void evaluatesMojangRulesInOrderWithLauncherFeaturesDisabled() {
        var platform = MojangPlatform.from(Map.of("os.name", "Windows 11", "os.arch", "amd64", "os.version", "10.0"));
        assertTrue(platform.allows(null));
        assertFalse(platform.allows(rules("[]")));
        assertFalse(platform.allows(rules("""
                [{"action":"allow"},{"action":"disallow","os":{"name":"windows","arch":"amd64","version":"^10"}},
                 {"action":"allow","features":{"is_demo_user":true}}]
                """)));
        assertTrue(platform.allows(rules("""
                [{"action":"disallow"},{"action":"allow","features":{"is_demo_user":false}}]
                """)));
        assertEquals("natives-windows-64", platform.nativeClassifier("natives-windows-${arch}"));
    }

    @Test
    void offlineCacheChecksHashEvenWhenTheSizeMatches() throws IOException {
        var store = offline();
        Path file = Files.writeString(root.resolve("data"), "good");
        String sha = CacheStore.digest(file, "SHA-1");
        assertFalse(store.fetch("https://example.invalid/data", sha, 4, file, false));
        Files.writeString(file, "oops");
        String message = assertThrows(IOException.class, () -> store.fetch("https://example.invalid/data", sha, 4, file, false)).getMessage();
        assertTrue(message.contains(file.toString()));
        assertTrue(message.contains("retry without --offline"));
    }

    @Test
    void failedVerificationDoesNotReplaceTheOldCacheEntry() throws IOException {
        Path file = Files.writeString(root.resolve("data"), "good");
        assertThrows(IOException.class, () -> CacheStore.replace(file, temporary -> {
            Files.writeString(temporary, "bad");
            throw new IOException("checksum failed");
        }));
        assertEquals("good", Files.readString(file));
    }

    @Test
    void checksBundleAndRepairsAnExtractedArtifactOffline() throws IOException {
        byte[] server = "server fixture".getBytes(StandardCharsets.UTF_8);
        byte[] library = "library fixture".getBytes(StandardCharsets.UTF_8);
        String serverHash = CacheStore.digest(Files.write(root.resolve("expected-server"), server), "SHA-256");
        String libraryHash = CacheStore.digest(Files.write(root.resolve("expected-library"), library), "SHA-256");
        Path bundle = root.resolve("versions/fixture/fixture-server-bundle.jar");
        Files.createDirectories(bundle.getParent());
        try (var zip = new ZipOutputStream(Files.newOutputStream(bundle))) {
            entry(zip, "META-INF/versions.list", (serverHash + "\tfixture\tfixture/server.jar\n").getBytes(StandardCharsets.UTF_8));
            entry(zip, "META-INF/libraries.list", (libraryHash + "\tfixture:library:1\tfixture/library.jar\n").getBytes(StandardCharsets.UTF_8));
            entry(zip, "META-INF/versions/fixture/server.jar", server);
            entry(zip, "META-INF/libraries/fixture/library.jar", library);
        }
        var files = new MinecraftFiles(offline(), Logging.getLogger(getClass()), """
                {"id":"fixture","downloads":{"server":{"url":"https://example.invalid/server.jar","sha1":"%s","size":%s}}}
                """.formatted(CacheStore.digest(bundle, "SHA-1"), Files.size(bundle)));
        var paths = List.of(root.resolve("versions/fixture/server/versions/fixture/server.jar"),
                root.resolve("versions/fixture/server/libraries/fixture/library.jar"));
        assertEquals(paths, files.server());
        assertArrayEquals(server, Files.readAllBytes(paths.get(0)));
        assertArrayEquals(library, Files.readAllBytes(paths.get(1)));
        Files.writeString(paths.get(1), "not the library");
        assertEquals(paths, files.server());
        assertArrayEquals(library, Files.readAllBytes(paths.get(1)));
    }

    private CacheStore offline() {
        return new CacheStore(root, true, Logging.getLogger(getClass()));
    }

    private static com.google.gson.JsonArray rules(String array) {
        return com.google.gson.JsonParser.parseString(array).getAsJsonArray();
    }

    private static void entry(ZipOutputStream zip, String name, byte[] bytes) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(bytes);
        zip.closeEntry();
    }
}
