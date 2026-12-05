package dev.weft.loader.mod;

import dev.weft.loader.WeftException;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Extracts Jar-in-Jar entries into a content-addressed cache under {@code <gameDir>/.weft/nested/}. */
final class NestedJars {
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
            if (Files.isRegularFile(target) && Files.size(target) == bytes.length) {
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
}
