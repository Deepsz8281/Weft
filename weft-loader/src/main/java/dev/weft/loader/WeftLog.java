package dev.weft.loader;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/**
 * Weft's log. Lines go to the console and, once {@link #openFile} has run, also to a file: Weft logs before
 * Minecraft starts its own logging, so its lines would otherwise be missing from {@code logs/latest.log}.
 */
public final class WeftLog {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ISO_LOCAL_TIME;
    private static PrintWriter file;
    private static Path filePath;

    private WeftLog() {}

    /**
     * Starts copying every line to {@code path}. The previous launch's file is kept as {@code <name>-previous.<ext>}.
     * Failure only warns.
     */
    public static synchronized void openFile(Path path) {
        if (file != null) {
            return;
        }
        try {
            Files.createDirectories(path.getParent());
            if (Files.isRegularFile(path)) {
                // Keep the last launch's log: after a crash, the relaunch would otherwise overwrite it.
                String name = path.getFileName().toString();
                int dot = name.lastIndexOf('.');
                String previous = dot < 0 ? name + "-previous" : name.substring(0, dot) + "-previous" + name.substring(dot);
                Files.move(path, path.resolveSibling(previous), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            file = new PrintWriter(Files.newBufferedWriter(path, StandardCharsets.UTF_8), true);
            filePath = path;
        } catch (IOException | RuntimeException e) {
            warn("Could not write the Weft log to " + path + ": " + e);
        }
    }

    /** The log file of this launch, or {@code null} if there is none. */
    public static synchronized Path filePath() {
        return filePath;
    }

    public static void info(String message) {
        System.out.println("[Weft] " + message);
        toFile("INFO", message);
    }

    public static void warn(String message) {
        System.err.println("[Weft] WARN: " + message);
        toFile("WARN", message);
    }

    public static void error(String message) {
        System.err.println("[Weft] ERROR: " + message);
        toFile("ERROR", message);
    }

    private static synchronized void toFile(String level, String message) {
        if (file != null) {
            file.println("[" + TIME.format(LocalTime.now().truncatedTo(ChronoUnit.MILLIS)) + "] [" + level + "] " + message);
        }
    }
}
