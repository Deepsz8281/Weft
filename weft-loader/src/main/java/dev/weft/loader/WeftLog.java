package dev.weft.loader;

public final class WeftLog {
    private WeftLog() {}

    public static void info(String message) {
        System.out.println("[Weft] " + message);
    }

    public static void warn(String message) {
        System.err.println("[Weft] WARN: " + message);
    }

    public static void error(String message) {
        System.err.println("[Weft] ERROR: " + message);
    }
}
