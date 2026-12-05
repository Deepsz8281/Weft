package dev.weft.loader.launch;

public enum LaunchSide {
    CLIENT("client", "net.minecraft.client.main.Main"),
    SERVER("server", "net.minecraft.server.Main");

    private final String id;
    private final String mainClass;

    LaunchSide(String id, String mainClass) {
        this.id = id;
        this.mainClass = mainClass;
    }

    public String id() {
        return id;
    }

    String mainClass() {
        return mainClass;
    }

    String mainResource() {
        return mainClass.replace('.', '/') + ".class";
    }
}
