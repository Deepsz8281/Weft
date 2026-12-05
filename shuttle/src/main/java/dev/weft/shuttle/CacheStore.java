package dev.weft.shuttle;

import org.gradle.api.logging.Logger;

import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.concurrent.ConcurrentHashMap;

final class CacheStore {
    private static final ConcurrentHashMap<Path, Object> MONITORS = new ConcurrentHashMap<>();
    private final Path root;
    private final boolean offline;
    private final Logger log;

    CacheStore(Path root, boolean offline, Logger log) {
        this.root = root.toAbsolutePath().normalize();
        this.offline = offline;
        this.log = log;
    }

    Path path(String relative) throws IOException {
        return inside(root, relative);
    }

    boolean offline() {
        return offline;
    }

    <T> T locked(String scope, IoSupplier<T> body) throws IOException {
        Path lock = path("locks/" + scope + ".lock");
        Files.createDirectories(lock.getParent());
        // Gradle may have loaded Shuttle in more than one class loader; the OS lock also covers other daemons.
        synchronized (MONITORS.computeIfAbsent(lock, ignored -> new Object())) {
            try (var channel = FileChannel.open(lock, StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
                while (true) {
                    try (var ignored = channel.lock()) {
                        return body.get();
                    } catch (OverlappingFileLockException busyInThisJvm) {
                        try {
                            Thread.sleep(50);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new IOException("Interrupted waiting for Shuttle's cache lock " + lock, e);
                        }
                    }
                }
            }
        }
    }

    boolean fetch(String url, String sha1, long size, Path target, boolean report) throws IOException {
        if (!sha1.matches("[0-9a-f]{40}")) {
            throw new IOException("Invalid Mojang SHA-1 for " + target + ": " + sha1);
        }
        if (matches(target, "SHA-1", sha1, size)) {
            return false;
        }
        download(url, target, report, file -> {
            if (!matches(file, "SHA-1", sha1, size)) {
                throw new IOException("Size or SHA-1 does not match Mojang metadata for " + target);
            }
        });
        return true;
    }

    void download(String url, Path target, boolean report, IoAction verifier) throws IOException {
        if (offline) {
            throw new IOException("Missing or invalid cached file: " + target + " (retry without --offline)");
        }
        URI uri = URI.create(url);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
            throw new IOException("Expected an HTTPS download URL: " + url);
        }
        if (report) {
            log.lifecycle("[Shuttle] Downloading {}", url);
        }
        IOException failure = null;
        for (int attempt = 0; attempt < 3 && !Thread.currentThread().isInterrupted(); attempt++) {
            try {
                replace(target, temp -> {
                    var connection = (HttpURLConnection) uri.toURL().openConnection();
                    connection.setConnectTimeout(15_000);
                    connection.setReadTimeout(30_000);
                    connection.setRequestProperty("User-Agent", "Weft Shuttle");
                    try {
                        int status = connection.getResponseCode();
                        if (status != 200) {
                            throw new IOException("HTTP " + status + " from " + uri);
                        }
                        try (var body = connection.getInputStream()) {
                            Files.copy(body, temp, StandardCopyOption.REPLACE_EXISTING);
                        }
                        verifier.run(temp);
                    } finally {
                        connection.disconnect();
                    }
                });
                return;
            } catch (IOException e) {
                failure = e;
            }
        }
        throw new IOException("Could not download " + url + " to " + target, failure);
    }

    static Path inside(Path root, String relative) throws IOException {
        if (relative.indexOf('\\') >= 0 || relative.indexOf(':') >= 0 || relative.indexOf('\0') >= 0) {
            throw new IOException("Invalid relative path: " + relative);
        }
        for (String part : relative.split("/", -1)) {
            if (part.isEmpty() || part.equals(".") || part.equals("..")) {
                throw new IOException("Invalid relative path: " + relative);
            }
        }
        return root.resolve(relative);
    }

    static boolean matches(Path file, String algorithm, String expected, long size) throws IOException {
        return Files.isRegularFile(file) && (size < 0 || Files.size(file) == size)
                && expected.equals(digest(file, algorithm));
    }

    static String digest(Path file, String algorithm) throws IOException {
        try {
            var digest = MessageDigest.getInstance(algorithm);
            try (var in = new DigestInputStream(Files.newInputStream(file), digest)) {
                in.transferTo(OutputStream.nullOutputStream());
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("This JVM does not provide " + algorithm, e);
        }
    }

    static void replace(Path target, IoAction writer) throws IOException {
        Files.createDirectories(target.getParent());
        Path temp = Files.createTempFile(target.getParent(), ".shuttle-", ".part");
        try {
            writer.run(temp);
            move(temp, target);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    static void move(Path from, Path to) throws IOException {
        try {
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    @FunctionalInterface interface IoSupplier<T> { T get() throws IOException; }
    @FunctionalInterface interface IoAction { void run(Path path) throws IOException; }
}
