package dev.weft.shuttle;

import com.google.gson.JsonObject;
import org.gradle.api.logging.Logger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.zip.ZipFile;

final class MinecraftFiles {
    private static final String ASSET_CDN = "https://resources.download.minecraft.net/";
    static final String CLIENT_MODULE = "dev.weft.minecraft:client:";
    private final CacheStore cache;
    private final Logger log;
    private final JsonObject metadata;
    private final String version;

    MinecraftFiles(CacheStore cache, Logger log, String metadata) throws IOException {
        this.cache = cache;
        this.log = log;
        this.metadata = MinecraftMetadata.parse(metadata, "Mojang version JSON");
        this.version = MinecraftMetadata.id(this.metadata);
    }

    String version() { return version; }
    JsonObject metadata() { return metadata; }

    Path sourcesJar() throws IOException { return localClientFile("-sources.jar"); }

    private Path localClientFile(String suffix) throws IOException {
        return cache.path("maven/dev/weft/minecraft/client/" + version + "/client-" + version + suffix);
    }

    Client client(MojangPlatform platform) throws IOException {
        return cache.locked("client-" + version, () -> {
            Path jar = localClientFile(".jar");
            MinecraftMetadata.fetch(cache, download("client"), jar);
            Path pom = localClientFile(".pom");
            String pomXml = """
                    <project xmlns="http://maven.apache.org/POM/4.0.0">
                      <modelVersion>4.0.0</modelVersion>
                      <groupId>dev.weft.minecraft</groupId><artifactId>client</artifactId><version>%s</version>
                    </project>
                    """.formatted(version);
            if (!Files.isRegularFile(pom) || !pomXml.equals(Files.readString(pom))) {
                CacheStore.replace(pom, file -> Files.writeString(file, pomXml));
            }
            var libraries = new LinkedHashSet<Path>();
            var nativeArchives = new ArrayList<NativeArchive>();
            for (var raw : metadata.getAsJsonArray("libraries")) {
                var library = raw.getAsJsonObject();
                if (!platform.allows(library.getAsJsonArray("rules"))) {
                    continue;
                }
                var downloads = library.getAsJsonObject("downloads");
                if (downloads.has("artifact")) {
                    // In 26.1.2 OS-specific native artifacts are regular classpath JARs too.
                    libraries.add(library(downloads.getAsJsonObject("artifact")));
                }
                var natives = library.getAsJsonObject("natives");
                if (natives != null && natives.has(platform.os())) {
                    String classifier = platform.nativeClassifier(natives.get(platform.os()).getAsString());
                    var classifiers = downloads.getAsJsonObject("classifiers");
                    if (classifiers == null || !classifiers.has(classifier)) {
                        throw new IOException(library.get("name") + ": missing native classifier " + classifier);
                    }
                    Path archive = library(classifiers.getAsJsonObject(classifier));
                    var excludes = new ArrayList<String>();
                    var extract = library.getAsJsonObject("extract");
                    if (extract != null && extract.has("exclude")) {
                        extract.getAsJsonArray("exclude").forEach(value -> excludes.add(value.getAsString()));
                    }
                    nativeArchives.add(new NativeArchive(archive, List.copyOf(excludes)));
                }
            }
            return new Client(jar, List.copyOf(libraries), List.copyOf(nativeArchives));
        });
    }

    List<Path> server() throws IOException {
        return cache.locked("server-" + version, () -> {
            Path bundle = cache.path("versions/" + version + "/" + version + "-server-bundle.jar");
            MinecraftMetadata.fetch(cache, download("server"), bundle);
            Path extracted = cache.path("versions/" + version + "/server");
            try (var zip = new ZipFile(bundle.toFile())) {
                var versions = bundleIndex(zip, "versions");
                var target = versions.stream().filter(row -> row.id().equals(version)).toList();
                if (target.size() != 1) {
                    throw new IOException(bundle + ": expected one entry for " + version + " in META-INF/versions.list");
                }
                var classpath = new ArrayList<Path>();
                classpath.add(extract(zip, extracted, "versions", target.get(0)));
                for (var row : bundleIndex(zip, "libraries")) {
                    classpath.add(extract(zip, extracted, "libraries", row));
                }
                return List.copyOf(classpath);
            }
        });
    }

    private static List<BundleRow> bundleIndex(ZipFile bundle, String name) throws IOException {
        String index = "META-INF/" + name + ".list";
        var file = bundle.getEntry(index);
        if (file == null || file.isDirectory()) {
            throw new IOException(bundle.getName() + ": missing " + index);
        }
        var rows = new ArrayList<BundleRow>();
        var paths = new LinkedHashSet<String>();
        try (var reader = new BufferedReader(new InputStreamReader(bundle.getInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            int number = 0;
            while ((line = reader.readLine()) != null) {
                number++;
                if (line.isBlank()) {
                    continue;
                }
                String[] fields = line.split("\t", -1);
                if (fields.length != 3 || !fields[0].matches("[0-9a-f]{64}") || fields[1].isBlank()
                        || !fields[2].endsWith(".jar") || !paths.add(fields[2])) {
                    throw new IOException(bundle.getName() + ": invalid row in " + index + ":" + number);
                }
                rows.add(new BundleRow(fields[0], fields[1], fields[2]));
            }
        }
        return rows;
    }

    private static Path extract(ZipFile zip, Path root, String folder, BundleRow row) throws IOException {
        String path = folder + "/" + row.path();
        Path destination = CacheStore.inside(root, path);
        var entry = zip.getEntry("META-INF/" + path);
        if (entry == null || entry.isDirectory()) {
            throw new IOException(zip.getName() + ": missing bundled artifact META-INF/" + path);
        }
        if (!CacheStore.matches(destination, "SHA-256", row.sha256(), entry.getSize())) {
            CacheStore.replace(destination, temp -> {
                try (var input = zip.getInputStream(entry)) {
                    Files.copy(input, temp, StandardCopyOption.REPLACE_EXISTING);
                }
                if (!CacheStore.matches(temp, "SHA-256", row.sha256(), entry.getSize())) {
                    throw new IOException(zip.getName() + ": SHA-256 mismatch for " + entry.getName());
                }
            });
        }
        return destination;
    }

    Assets assets() throws IOException {
        var index = metadata.getAsJsonObject("assetIndex");
        String id = MinecraftMetadata.id(index);
        return cache.locked("assets", () -> {
            Path file = cache.path("assets/indexes/" + id + ".json");
            MinecraftMetadata.fetch(cache, index, file);
            var objects = new LinkedHashMap<String, Long>();
            for (var item : MinecraftMetadata.read(file).getAsJsonObject("objects").entrySet()) {
                var object = item.getValue().getAsJsonObject();
                String hash = object.get("hash").getAsString();
                if (!hash.matches("[0-9a-f]{40}")) {
                    throw new IOException(file + ": invalid SHA-1 for asset '" + item.getKey() + "'");
                }
                objects.put(hash, object.get("size").getAsLong());
            }
            Path root = cache.path("assets");
            log.info("[Shuttle] Checking {} Minecraft assets in {}", objects.size(), root);
            int downloaded = assetObjects(root, objects);
            log.lifecycle("[Shuttle] Verified {} assets ({} downloaded) in {}", objects.size(), downloaded, root);
            return new Assets(id, root);
        });
    }

    private int assetObjects(Path root, Map<String, Long> objects) throws IOException {
        var entries = new ArrayList<>(objects.entrySet());
        var workers = new ArrayList<Callable<Integer>>();
        int threads = 12;
        for (int worker = 0; worker < threads; worker++) {
            int first = worker;
            workers.add(() -> {
                int downloaded = 0;
                for (int i = first; i < entries.size(); i += threads) {
                    var asset = entries.get(i);
                    String hash = asset.getKey();
                    String path = hash.substring(0, 2) + "/" + hash;
                    if (cache.fetch(ASSET_CDN + path, hash, asset.getValue(), root.resolve("objects/" + path), false)) {
                        downloaded++;
                    }
                }
                return downloaded;
            });
        }
        var executor = Executors.newFixedThreadPool(threads);
        try {
            int downloaded = 0;
            for (var check : executor.invokeAll(workers)) {
                downloaded += check.get();
            }
            return downloaded;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while checking Minecraft asset objects in " + root, e);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof IOException cause) {
                throw cause;
            }
            throw new IOException("Could not prepare Minecraft asset objects in " + root, e.getCause());
        } finally {
            executor.shutdownNow();
        }
    }

    Path loggingConfiguration() throws IOException {
        var logging = metadata.getAsJsonObject("logging");
        if (logging == null || !logging.has("client")) {
            return null;
        }
        var artifact = logging.getAsJsonObject("client").getAsJsonObject("file");
        return cache.locked("log-configs", () -> {
            Path target = cache.path("log_configs/" + MinecraftMetadata.id(artifact));
            MinecraftMetadata.fetch(cache, artifact, target);
            return target;
        });
    }

    JsonObject download(String side) { return metadata.getAsJsonObject("downloads").getAsJsonObject(side); }

    private Path library(JsonObject artifact) throws IOException {
        String hash = artifact.get("sha1").getAsString();
        if (!hash.matches("[0-9a-f]{40}")) {
            throw new IOException("Invalid Mojang SHA-1 for library " + artifact.get("path"));
        }
        Path target = cache.path("libraries/" + hash + "/" + artifact.get("path").getAsString());
        MinecraftMetadata.fetch(cache, artifact, target);
        return target;
    }

    record Client(Path jar, List<Path> libraries, List<NativeArchive> nativeArchives) {
        void extractLegacyNatives(Path directory) throws IOException {
            for (var archive : nativeArchives) {
                try (var zip = new ZipFile(archive.jar().toFile())) {
                    var files = zip.entries();
                    while (files.hasMoreElements()) {
                        var entry = files.nextElement();
                        String name = entry.getName();
                        if (entry.isDirectory() || name.startsWith("META-INF/") || archive.excludes().stream().anyMatch(name::startsWith)) {
                            continue;
                        }
                        CacheStore.replace(CacheStore.inside(directory, name), temp -> {
                            try (var in = zip.getInputStream(entry)) {
                                Files.copy(in, temp, StandardCopyOption.REPLACE_EXISTING);
                            }
                        });
                    }
                }
            }
        }
    }

    record Assets(String index, Path root) {}
    private record NativeArchive(Path jar, List<String> excludes) {}
    private record BundleRow(String sha256, String id, String path) {}
}
