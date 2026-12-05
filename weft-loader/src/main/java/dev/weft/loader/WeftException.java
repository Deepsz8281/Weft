package dev.weft.loader;

import java.util.List;

public final class WeftException extends RuntimeException {
    public WeftException(String message) {
        super(message);
    }

    public WeftException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * Fails with every collected problem at once. One problem keeps its plain message; several become a
     * list under {@code "<count> <heading>:"}, one {@code " - "} line each.
     */
    public static void throwIfAny(List<String> problems, String heading) {
        if (problems.size() == 1) {
            throw new WeftException(problems.getFirst());
        }
        if (!problems.isEmpty()) {
            throw new WeftException(problems.size() + " " + heading + ":\n - " + String.join("\n - ", problems));
        }
    }
}
