package dev.weft.loader.mixin;

final class LifecycleTargets {
    private LifecycleTargets() {}

    // VERIFY: javap -classpath "$server" -p -c -s net.minecraft.core.registries.BuiltInRegistries
    static final String REGISTRIES = "net.minecraft.core.registries.BuiltInRegistries";
    static final String BOOTSTRAP = "bootStrap()V";
    static final String FREEZE = "freeze()V";

    // VERIFY: javap -classpath "$client" -p -c -s net.minecraft.client.ClientBootstrap
    static final String CLIENT = "net.minecraft.client.ClientBootstrap";
    static final String CLIENT_BOOTSTRAP = "bootstrap()V";

    // VERIFY: javap -classpath "$client" -p -c -s net.minecraft.client.Minecraft
    static final String MINECRAFT = "net.minecraft.client.Minecraft";
    static final String CLIENT_INIT = "<init>(Lnet/minecraft/client/main/GameConfig;)V";
    static final String CLIENT_INSTANCE = "Lnet/minecraft/client/Minecraft;instance:Lnet/minecraft/client/Minecraft;";

    // VERIFY: javap -classpath "$server" -p -c -s net.minecraft.server.Main
    static final String SERVER = "net.minecraft.server.Main";
    static final String SERVER_MAIN = "main([Ljava/lang/String;)V";
    static final String VALIDATE = "Lnet/minecraft/server/Bootstrap;validate()V";

    // VERIFY: javap -classpath "$server" -p -c -s net.minecraft.server.dedicated.DedicatedServer
    static final String DEDICATED = "net.minecraft.server.dedicated.DedicatedServer";
    static final String DEDICATED_INIT = "initServer()Z";

    // VERIFY: javap -classpath "$server" -p -c -s net.minecraft.SystemReport
    static final String SYSTEM_REPORT = "net.minecraft.SystemReport";

    // VERIFY: javap -classpath "$client" -p -s net.minecraft.CrashReport (same constructor in the server JAR)
    static final String CRASH_REPORT = "net.minecraft.CrashReport";
    static final String CRASH_REPORT_INIT = "<init>(Ljava/lang/String;Ljava/lang/Throwable;)V";
}
