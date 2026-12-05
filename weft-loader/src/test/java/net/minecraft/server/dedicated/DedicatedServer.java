package net.minecraft.server.dedicated;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;

public final class DedicatedServer {
    public void start() {
        if (!initServer()) {
            throw new AssertionError("The Mixin changed the return value");
        }
    }

    protected boolean initServer() {
        var fabric = FabricLoader.getInstance();
        if (fabric.getEnvironmentType() == EnvType.SERVER ? fabric.getGameInstance() != this
                : fabric.getGameInstance() == this) throw new AssertionError("Wrong Fabric game instance");
        System.out.println("fixture: starting listener");
        return true;
    }
}
