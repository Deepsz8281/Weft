package dev.weft.loader;

public final class WeftException extends RuntimeException {
    public WeftException(String message) {
        super(message);
    }

    public WeftException(String message, Throwable cause) {
        super(message, cause);
    }
}
