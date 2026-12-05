package net.minecraft.client;

import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.main.GameConfig;
import net.fabricmc.loader.api.FabricLoader;

public final class Minecraft {
    private static Minecraft instance;

    public Minecraft(GameConfig config) {
        instance = this;
        if (FabricLoader.getInstance().getGameInstance() != instance) throw new AssertionError("Missing client instance");
    }

    public void finishLoading() {
        onGameLoadFinished(new GameLoadCookie());
    }

    private void onGameLoadFinished(GameLoadCookie cookie) {
        System.out.println("fixture: building initial screens");
        new TitleScreen().added();
    }

    private record GameLoadCookie() {}
}
