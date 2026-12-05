package dev.weft.loader.launch;

public final class WeftServer {
    private WeftServer() {}

    public static void main(String[] args) throws Throwable {
        WeftLauncher.launch(LaunchSide.SERVER, args);
    }
}
