package dev.weft.loader.mod;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NestedJarsTest {
    @TempDir Path cache;

    @Test
    void prunesOnlyLongUnusedJarsAndStaleTemporaryFiles() throws IOException {
        Path oldJar = file("aaaa-old.jar", NestedJars.UNUSED_FOR.plusDays(1));
        Path recentJar = file("bbbb-recent.jar", NestedJars.UNUSED_FOR.minusDays(1));
        Path staleTemp = file("partial.jar123.tmp", Duration.ofDays(2));
        Path freshTemp = file("busy.jar456.tmp", Duration.ofMinutes(5));
        Path unrelated = file("notes.txt", Duration.ofDays(400));

        new NestedJars(cache).prune();

        assertFalse(Files.exists(oldJar));
        assertFalse(Files.exists(staleTemp));
        for (Path kept : List.of(recentJar, freshTemp, unrelated)) {
            assertTrue(Files.exists(kept), kept.toString());
        }
    }

    @Test
    void ignoresAMissingCache() {
        assertDoesNotThrow(() -> new NestedJars(cache.resolve("missing")).prune());
    }

    private Path file(String name, Duration age) throws IOException {
        Path file = Files.writeString(cache.resolve(name), name);
        Files.setLastModifiedTime(file, FileTime.from(Instant.now().minus(age)));
        return file;
    }
}
