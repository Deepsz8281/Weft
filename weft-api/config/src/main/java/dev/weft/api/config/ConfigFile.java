package dev.weft.api.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import dev.weft.api.loader.ModContext;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * A typed JSON configuration that reloads on read. Keep one handle per file and use immutable
 * values (for example, records). The handle is thread-safe and does not start filesystem watchers.
 *
 * @param <T> the configuration value type
 */
public final class ConfigFile<T> implements Supplier<T> {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).setPrettyPrinting().create();
    private static final System.Logger LOGGER = System.getLogger(ConfigFile.class.getName());

    private final Path path;
    private final Codec<T> codec;
    private T lastGood;
    private String observed;
    private boolean unreadable;

    private ConfigFile(Path path, Codec<T> codec, T defaults) {
        this.path = path;
        this.codec = codec;
        this.lastGood = defaults;
    }

    /**
     * Opens {@code config/<modId>/<name>.json}. Writes valid defaults only when the file does not
     * exist. Invalid existing files are left untouched and reads fall back to the last valid value,
     * initially the supplied defaults.
     *
     * @param context the owning mod's context
     * @param name the filename stem, using only lowercase ASCII letters, digits, underscores or hyphens
     * @param codec the JSON schema and validation for the configuration
     * @param defaults the initial value, which must be valid according to the codec
     * @param <T> the configuration value type
     * @return a handle for reading the configuration
     * @throws IllegalArgumentException if the name or defaults are invalid
     * @throws UncheckedIOException if the configuration directory or initial file cannot be created
     */
    public static <T> ConfigFile<T> open(ModContext context, String name, Codec<T> codec, T defaults) {
        return open(filePath(context.configDir(), name), codec, defaults);
    }

    static Path filePath(Path directory, String name) {
        if (!name.matches("[a-z0-9_-]+")) throw new IllegalArgumentException("Invalid config name: " + name);
        return directory.resolve(name + ".json");
    }

    static <T> ConfigFile<T> open(Path path, Codec<T> codec, T defaults) {
        var config = new ConfigFile<>(path, Objects.requireNonNull(codec, "codec"), Objects.requireNonNull(defaults, "defaults"));
        var json = codec.encodeStart(JsonOps.INSTANCE, defaults).getOrThrow(IllegalArgumentException::new);
        codec.parse(JsonOps.INSTANCE, json).getOrThrow(IllegalArgumentException::new);
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, JSON.toJson(json) + "\n", StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (FileAlreadyExistsException ignored) {
            // Never replace an existing file, even if it cannot be decoded.
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create config " + path, e);
        }
        return config;
    }

    /** Returns the path editors should save to. */
    public Path path() { return path; }

    /**
     * Reads the current file and decodes changed contents. Invalid, missing or unreadable files
     * keep the last valid value, and a persistent failure is logged only once until the file changes
     * or becomes readable again. This call does disk I/O; do not poll it from latency-sensitive code.
     *
     * @return the most recent valid configuration read by this handle, or the defaults
     */
    @Override
    public synchronized T get() {
        String contents;
        try {
            contents = Files.readString(path);
        } catch (IOException e) {
            if (!unreadable) warn(e);
            unreadable = true;
            observed = null;
            return lastGood;
        }
        unreadable = false;
        if (!contents.equals(observed)) {
            observed = contents;
            try {
                var json = JSON.fromJson(contents, JsonElement.class);
                if (json == null) throw new JsonParseException("Empty JSON document");
                lastGood = Objects.requireNonNull(codec.parse(JsonOps.INSTANCE, json).getOrThrow(), "decoded configuration");
            } catch (JsonParseException | IllegalStateException | IllegalArgumentException e) {
                warn(e);
            }
        }
        return lastGood;
    }

    private void warn(Exception e) {
        LOGGER.log(System.Logger.Level.WARNING, "Config {0}: keeping the last valid value ({1})", path, e.getMessage());
    }
}
