package dev.weft.loader.launch;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.*;

/** The directory index must find exactly what a linear classpath search finds, in the same order. */
class ClassIndexTest {
    @TempDir Path temp;

    @Test
    void keepsClasspathOrderAcrossArchivesAndDirectories() throws IOException {
        Path first = jar("first.jar", Map.of("shared/data.txt", "first", "only/first.txt", "first"));
        Path output = Files.createDirectories(temp.resolve("output"));
        Files.createDirectories(output.resolve("shared"));
        Files.writeString(output.resolve("shared/data.txt"), "output");
        Path second = jar("second.jar", Map.of("shared/data.txt", "second", "deep/nested/dir/file.txt", "second"));

        try (var loader = new WeftClassLoader(getClass().getClassLoader(), List.of(second, output, first))) {
            assertEquals("second", read(loader.getResource("shared/data.txt")));
            List<String> all = Collections.list(loader.getResources("shared/data.txt")).stream().map(ClassIndexTest::read).toList();
            assertEquals(List.of("second", "output", "first"), all.subList(0, 3));
            assertEquals("first", read(loader.getResource("only/first.txt")));
            assertEquals("second", read(loader.getResource("deep/nested/dir/file.txt")));
            assertNull(loader.getResource("missing/file.txt"));
        }
    }

    @Test
    void seesFilesAddedToADevelopmentOutputLater() throws IOException {
        Path output = Files.createDirectories(temp.resolve("output"));
        try (var loader = new WeftClassLoader(getClass().getClassLoader(), List.of(output))) {
            assertNull(loader.getResource("late/file.txt"));
            Files.createDirectories(output.resolve("late"));
            Files.writeString(output.resolve("late/file.txt"), "late");
            assertEquals("late", read(loader.getResource("late/file.txt")));
        }
    }

    private Path jar(String name, Map<String, String> files) throws IOException {
        Path jar = temp.resolve(name);
        try (var out = new JarOutputStream(Files.newOutputStream(jar))) {
            for (var file : files.entrySet()) {
                out.putNextEntry(new JarEntry(file.getKey()));
                out.write(file.getValue().getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        return jar.toRealPath();
    }

    private static String read(URL url) {
        assertNotNull(url);
        try (InputStream in = url.openStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }
}
