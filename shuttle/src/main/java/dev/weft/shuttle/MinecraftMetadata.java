package dev.weft.shuttle;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.logging.Logging;
import org.gradle.api.provider.Property;
import org.gradle.api.provider.ValueSource;
import org.gradle.api.provider.ValueSourceParameters;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** A lazy, configuration-cache-tracked source for Mojang's selected version JSON. */
public abstract class MinecraftMetadata implements ValueSource<String, MinecraftMetadata.Parameters> {
    private static final String MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();

    public interface Parameters extends ValueSourceParameters {
        DirectoryProperty getCacheDirectory();
        Property<String> getMinecraftVersion();
        Property<Boolean> getOffline();
    }

    @Override
    public String obtain() {
        var parameters = getParameters();
        String version = fixedVersion(parameters.getMinecraftVersion().get(), "weft.minecraft");
        var cache = new CacheStore(parameters.getCacheDirectory().get().getAsFile().toPath(),
                parameters.getOffline().get(), Logging.getLogger(MinecraftMetadata.class));
        try {
            var entry = cache.locked("manifest", () -> resolve(cache, version));
            return cache.locked("metadata-" + version, () -> {
                Path file = cache.path("versions/" + version + "/" + version + ".json");
                fetch(cache, entry, file);
                String text = Files.readString(file);
                JsonObject metadata = parse(text, file.toString());
                if (!version.equals(id(metadata))) {
                    throw new IOException(file + ": expected Mojang metadata for " + version);
                }
                return text;
            });
        } catch (IOException e) {
            throw new GradleException("Could not resolve Minecraft " + version + ": " + e.getMessage(), e);
        }
    }

    private static JsonObject resolve(CacheStore cache, String version) throws IOException {
        Path file = cache.path("version_manifest_v2.json");
        JsonObject entry = null;
        if (Files.isRegularFile(file)) {
            try {
                entry = find(read(file), version);
            } catch (IOException e) {
                if (cache.offline()) {
                    throw e;
                }
            }
        }
        if (entry == null) {
            // Mojang publishes no separate digest for the top-level manifest. Authenticate it via HTTPS
            // and follow the SHA-1 chain from its selected entry to all versioned downloads.
            if (!cache.offline() || !Files.isRegularFile(file)) {
                cache.download(MANIFEST, file, true, temp -> find(read(temp), version));
                entry = find(read(file), version);
            }
            if (entry == null) {
                throw new IOException("Minecraft " + version + " is not in the "
                        + (cache.offline() ? "cached " : "") + "Mojang version manifest");
            }
        }
        return entry;
    }

    private static JsonObject find(JsonObject manifest, String version) throws IOException {
        if (!manifest.has("versions") || !manifest.get("versions").isJsonArray()) {
            throw new IOException("Mojang's version manifest has no 'versions' array");
        }
        for (var item : manifest.getAsJsonArray("versions")) {
            if (item.isJsonObject() && version.equals(id(item.getAsJsonObject()))) {
                return item.getAsJsonObject();
            }
        }
        return null;
    }

    static void fetch(CacheStore cache, JsonObject entry, Path file) throws IOException {
        if (!entry.has("url") || !entry.has("sha1")) {
            throw new IOException("Mojang metadata does not supply a URL and SHA-1 for " + file);
        }
        cache.fetch(entry.get("url").getAsString(), entry.get("sha1").getAsString(),
                entry.has("size") ? entry.get("size").getAsLong() : -1, file, true);
    }

    static JsonObject read(Path file) throws IOException {
        return parse(Files.readString(file), file.toString());
    }

    static JsonObject parse(String text, String label) throws IOException {
        try {
            JsonObject object = JSON.fromJson(text, JsonObject.class);
            if (object != null) {
                return object;
            }
        } catch (JsonParseException e) {
            throw new IOException(label + ": invalid JSON: " + e.getMessage(), e);
        }
        throw new IOException(label + ": expected a JSON object");
    }

    static String id(JsonObject object) {
        return object.has("id") ? object.get("id").getAsString() : "";
    }

    static String fixedVersion(String version, String field) {
        if (!version.matches("[A-Za-z0-9][A-Za-z0-9._+-]*") || version.endsWith("-SNAPSHOT") || version.endsWith(".")) {
            throw new GradleException(field + " must be a fixed, path-safe version; got '" + version + "'");
        }
        return version;
    }

    static int javaMajor(String metadata) {
        try {
            return parse(metadata, "Mojang version JSON").getAsJsonObject("javaVersion").get("majorVersion").getAsInt();
        } catch (IOException | NullPointerException | IllegalStateException e) {
            throw new GradleException("Mojang version JSON has no valid javaVersion.majorVersion", e);
        }
    }
}
