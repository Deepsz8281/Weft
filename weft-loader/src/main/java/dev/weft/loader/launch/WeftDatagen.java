package dev.weft.loader.launch;

import dev.weft.loader.WeftException;

import java.nio.file.Path;

/** Headless launcher used by Shuttle; deliberately does not call either game main class. */
public final class WeftDatagen {
    private WeftDatagen() {}

    public static void main(String[] args) throws Throwable {
        if (args.length != 1 || args[0].isBlank()) throw new WeftException("Usage: WeftDatagen <resource-output-directory>");
        WeftLauncher.launchDatagen(Path.of(args[0]).toAbsolutePath().normalize());
    }
}
