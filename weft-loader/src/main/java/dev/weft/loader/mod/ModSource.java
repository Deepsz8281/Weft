package dev.weft.loader.mod;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarFile;

public record ModSource(String label, List<Path> roots, boolean development) {
    public ModSource {
        roots = List.copyOf(roots);
    }

    public String kind() {
        return development ? "development mod's output directories" : "mod JAR";
    }

    /** Reads a file from the mod's JAR or output directories; returns {@code null} when it does not exist. */
    public byte[] readResource(String path) throws IOException {
        if (!ModDiscovery.validPath(path)) {
            throw new IllegalArgumentException("Not a relative resource path: " + path);
        }
        for (Path root : roots) {
            if (Files.isDirectory(root)) {
                Path file = root.resolve(path).normalize();
                if (file.startsWith(root) && Files.isRegularFile(file)) {
                    return Files.readAllBytes(file);
                }
                continue;
            }
            try (var jar = new JarFile(root.toFile(), false)) {
                var entry = jar.getJarEntry(path);
                if (entry != null && !entry.isDirectory()) {
                    try (InputStream in = jar.getInputStream(entry)) {
                        return in.readAllBytes();
                    }
                }
            }
        }
        return null;
    }
}
