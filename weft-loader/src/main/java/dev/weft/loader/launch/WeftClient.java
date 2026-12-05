package dev.weft.loader.launch;

import dev.weft.loader.WeftException;

import java.nio.file.Path;

public final class WeftClient {
    private WeftClient() {}

    public static void main(String[] args) throws Throwable {
        WeftLauncher.launch(LaunchSide.CLIENT, args);
    }

    static Path gameDirectory(String[] args) {
        String value = null;
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg.equals("--")) {
                break;
            }
            if (arg.equals("--gameDir") || arg.startsWith("--gameDir=")) {
                if (value != null) {
                    throw new WeftException("--gameDir was given more than once");
                }
                if (arg.equals("--gameDir")) {
                    if (++i == args.length || args[i].startsWith("--")) {
                        throw new WeftException("--gameDir requires a directory path");
                    }
                    value = args[i];
                } else {
                    value = arg.substring("--gameDir=".length());
                }
                if (value.isBlank()) {
                    throw new WeftException("--gameDir requires a directory path");
                }
            }
        }
        return Path.of(value == null ? "." : value).toAbsolutePath().normalize();
    }
}
