package dev.weft.loader.mod;

import dev.weft.loader.WeftException;
import dev.weft.loader.WeftLog;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.nio.file.attribute.FileTime;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/** Extracts Jar-in-Jar entries into a content-addressed cache under {@code <gameDir>/.weft/nested/}. */
final class NestedJars {
    /** Cached JARs unused for this long are deleted; mods updated or removed long ago no longer need them. */
    static final Duration UNUSED_FOR = Duration.ofDays(30);

    private final Path cache;

    NestedJars(Path cache) {
        this.cache = cache;
    }

    /** Returns the extracted file, or {@code null} for a development mod whose outputs do not contain it. */
    Path extract(ModSource source, String path) {
        try {
            byte[] bytes = source.readResource(path);
            if (bytes == null && source.development()) {
                return null; // Shuttle passes included JARs to development runs separately.
            }
            if (bytes == null) {
                throw ModDiscovery.invalid(source.label(), "declared nested JAR '" + path + "' does not exist in the mod");
            }
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            String fileName = path.substring(path.lastIndexOf('/') + 1);
            Path target = cache.resolve(digest.substring(0, 32) + "-" + fileName);
            // Compare contents, not just size: a damaged cache file would otherwise fail later as a broken JAR.
            if (Files.isRegularFile(target) && Files.size(target) == bytes.length
                    && java.util.Arrays.equals(Files.readAllBytes(target), bytes)) {
                touch(target);
                return target.toRealPath();
            }
            Files.createDirectories(cache);
            Path temp = Files.createTempFile(cache, fileName, ".tmp");
            try {
                Files.write(temp, bytes);
                try {
                    Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
            return target.toRealPath();
        } catch (IOException e) {
            throw new WeftException(source.label() + ": cannot extract nested JAR " + path, e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Marks a cached file as used, so {@link #prune} keeps it. */
    private static void touch(Path file) {
        try {
            Files.setLastModifiedTime(file, FileTime.from(Instant.now()));
        } catch (IOException ignored) {
            // A read-only cache still works; the file may just be pruned and extracted again later.
        }
    }

    /**
     * Deletes cached JARs that no launch has used for {@link #UNUSED_FOR}, and temporary files left by an
     * interrupted extraction. Every launch refreshes the files it uses, so another instance sharing this
     * game directory never loses a JAR it is running from. Failures only produce a warning.
     */
    void prune() {
        if (!Files.isDirectory(cache)) {
            return;
        }
        Instant now = Instant.now();
        int removed = 0;
        try (var files = Files.list(cache)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                String name = file.getFileName().toString();
                Duration limit = name.endsWith(".tmp") ? Duration.ofDays(1) : name.endsWith(".jar") ? UNUSED_FOR : null;
                if (limit == null || !Files.isRegularFile(file)) {
                    continue;
                }
                try {
                    if (Files.getLastModifiedTime(file).toInstant().plus(limit).isBefore(now) && Files.deleteIfExists(file)) {
                        removed++;
                    }
                } catch (IOException e) {
                    WeftLog.warn("Could not remove unused nested JAR " + file + ": " + e);
                }
            }
        } catch (IOException e) {
            WeftLog.warn("Could not clean the nested JAR cache " + cache + ": " + e);
        }
        if (removed > 0) {
            WeftLog.info("Removed " + removed + " unused nested JAR(s) from " + cache);
        }
    }
}
