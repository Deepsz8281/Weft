package net.minecraft.core.registries;

import net.minecraft.client.ClientBootstrap;

public final class BuiltInRegistries {
    public static void bootStrap() {
        createContents();
        if (Boolean.getBoolean("weft.fixture.delayedFreeze")) {
            System.out.println("fixture: early client hook");
            ClientBootstrap.bootstrap();
        }
        freeze();
    }

    private static void createContents() {
        System.setProperty("weft.fixture.bootstrapped", "true");
        System.out.println("fixture: registries ready");
    }

    private static void freeze() {
        System.setProperty("weft.fixture.frozen", "true");
        System.out.println("fixture: registries frozen");
    }
}
