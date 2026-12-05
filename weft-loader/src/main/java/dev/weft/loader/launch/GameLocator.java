package dev.weft.loader.launch;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.Strictness;
import dev.weft.loader.WeftException;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.jar.JarFile;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

record GameLocator(Path gameJar, List<Path> classpath, String minecraftVersion) {
    private static final String SERVER_BUNDLER = "net/minecraft/bundler/Main.class";

    static GameLocator locate(String classpathProperty, String expectedVersion, LaunchSide side) throws IOException {
        var classpath = new LinkedHashSet<Path>();
        for (String entry : classpathProperty.split(Pattern.quote(File.pathSeparator), -1)) {
            Path path = Path.of(entry).toAbsolutePath().normalize();
            if (Files.isDirectory(path) || Files.isRegularFile(path)) {
                classpath.add(path.toRealPath());
            }
        }

        String marker = side.mainResource();
        var candidates = new ArrayList<Path>();
        for (Path path : classpath) {
            if (Files.isRegularFile(path)) {
                try (var jar = new JarFile(path.toFile(), false, ZipFile.OPEN_READ, Runtime.version())) {
                    if (side == LaunchSide.SERVER && jar.getJarEntry(LaunchSide.CLIENT.mainResource()) != null) {
                        throw new WeftException(path.getFileName() + ": remove the Minecraft client JAR from the dedicated server classpath");
                    }
                    if (side == LaunchSide.SERVER && jar.getJarEntry(SERVER_BUNDLER) != null) {
                        throw new WeftException(path.getFileName() + ": use the extracted Minecraft server JAR and libraries, not the server bundle");
                    }
                    if (jar.getJarEntry(marker) != null) {
                        candidates.add(path);
                    }
                } catch (IOException e) {
                    throw new IOException("Cannot inspect classpath archive " + path, e);
                }
            } else if (Files.isRegularFile(path.resolve(marker))
                    || (side == LaunchSide.SERVER && Files.isRegularFile(path.resolve(LaunchSide.CLIENT.mainResource())))) {
                throw new WeftException("Found unpacked Minecraft classes in " + path + "; Weft expects the " + side.id() + " JAR");
            }
        }
        if (candidates.isEmpty()) {
            throw new WeftException("No Minecraft " + side.id() + " JAR on java.class.path contains " + marker);
        }
        if (candidates.size() != 1) {
            throw new WeftException("Multiple Minecraft " + side.id() + " JARs on java.class.path: " + candidates);
        }

        Path game = candidates.getFirst();
        String actualVersion = readVersion(game);
        if (!actualVersion.equals(expectedVersion)) {
            throw new WeftException(game.getFileName() + ": expected Minecraft " + expectedVersion + ", found " + actualVersion);
        }
        return new GameLocator(game, List.copyOf(classpath), actualVersion);
    }

    private static String readVersion(Path game) throws IOException {
        try (var jar = new JarFile(game.toFile(), false)) {
            var entry = jar.getJarEntry("version.json");
            if (entry == null) {
                throw new WeftException(game.getFileName() + ": missing version.json");
            }
            try (var reader = new InputStreamReader(jar.getInputStream(entry), StandardCharsets.UTF_8)) {
                var json = new GsonBuilder().setStrictness(Strictness.STRICT).create().fromJson(reader, JsonObject.class);
                if (json == null || !(json.get("id") instanceof JsonPrimitive id) || !id.isString() || id.getAsString().isBlank()) {
                    throw new WeftException(game.getFileName() + ": missing or invalid version.json id");
                }
                return id.getAsString();
            } catch (JsonParseException e) {
                throw new WeftException(game.getFileName() + ": invalid version.json", e);
            }
        }
    }
}
