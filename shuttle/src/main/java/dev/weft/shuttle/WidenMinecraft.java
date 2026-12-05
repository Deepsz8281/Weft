package dev.weft.shuttle;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;

/** Applies the mod's access widener to the verified client JAR for compilation and the IDE. */
@CacheableTask
public abstract class WidenMinecraft extends DefaultTask {
    private static final long FIXED_TIME = 315532800000L; // 1980-01-01, the earliest ZIP timestamp

    @InputFile @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getClientJar();

    @InputFile @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getAccessWidener();

    @OutputFile
    public abstract RegularFileProperty getOutput();

    @TaskAction
    public void widen() {
        Path input = getClientJar().get().getAsFile().toPath();
        Path widenerFile = getAccessWidener().get().getAsFile().toPath();
        Path output = getOutput().get().getAsFile().toPath();
        var widener = new AccessWidener();
        try (var reader = Files.newBufferedReader(widenerFile, StandardCharsets.UTF_8)) {
            widener.read(reader, widenerFile.getFileName().toString());
        } catch (IOException e) {
            throw new GradleException("Invalid access widener: " + e.getMessage(), e);
        }
        try {
            Files.createDirectories(output.getParent());
            Path temp = Files.createTempFile(output.getParent(), "widened", ".jar");
            try (var jar = new JarFile(input.toFile(), false);
                 var out = new JarOutputStream(Files.newOutputStream(temp))) {
                var entries = jar.entries();
                while (entries.hasMoreElements()) {
                    JarEntry entry = entries.nextElement();
                    if (entry.isDirectory() || entry.getName().startsWith("META-INF/") && isSignature(entry.getName())) {
                        continue; // Widened classes would no longer match Mojang's signature files.
                    }
                    byte[] bytes;
                    try (InputStream in = jar.getInputStream(entry)) {
                        bytes = in.readAllBytes();
                    }
                    String name = entry.getName();
                    if (name.endsWith(".class")) {
                        bytes = widener.apply(name.substring(0, name.length() - 6), bytes);
                    }
                    var copy = new JarEntry(name);
                    copy.setTime(FIXED_TIME);
                    out.putNextEntry(copy);
                    out.write(bytes);
                    out.closeEntry();
                }
            }
            Files.move(temp, output, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new GradleException("Could not widen " + input + ": " + e.getMessage(), e);
        }
        getLogger().lifecycle("[Shuttle] Widened {} class(es) for compilation", widener.targets().size());
    }

    private static boolean isSignature(String name) {
        String upper = name.toUpperCase(java.util.Locale.ROOT);
        return upper.endsWith(".SF") || upper.endsWith(".RSA") || upper.endsWith(".DSA") || upper.endsWith(".EC");
    }
}
