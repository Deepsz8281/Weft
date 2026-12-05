package net.minecraft.client.main;

import dev.weft.loader.launch.Entrypoints;
import net.minecraft.client.ClientBootstrap;
import net.minecraft.client.Minecraft;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.dedicated.DedicatedServer;

import java.util.Arrays;

public final class Main {
    public static void main(String[] args) {
        System.out.println("fixture: arguments " + Arrays.toString(args));
        if (Arrays.asList(args).contains("--fixture-delayed-registry-freeze")) {
            System.setProperty("weft.fixture.delayedFreeze", "true");
        }
        if (Arrays.asList(args).contains("--fixture-failing-init")) {
            System.setProperty("weft.fixture.failEntrypoint", "true");
        }
        try {
            Bootstrap.bootStrap();
        } catch (RuntimeException e) {
            assertNoContext();
            System.out.println("fixture: context cleared on failure");
            throw e;
        }
        assertNoContext();
        ClientBootstrap.bootstrap();
        ClientBootstrap.bootstrap();
        assertNoContext();
        var minecraft = new Minecraft(new GameConfig());
        minecraft.finishLoading();
        minecraft.finishLoading();
        new DedicatedServer().start(); // The shipped client JAR also contains this target; it must not be mixed in here.
    }

    private static void assertNoContext() {
        try {
            Entrypoints.currentContext(Main.class);
            throw new AssertionError("Former entrypoint leaked its context");
        } catch (IllegalStateException expected) {
            if (!expected.getMessage().contains("No Weft entrypoint")) throw expected;
        }
    }
}
