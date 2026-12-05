package weft.fixture;

import dev.weft.api.ClientModInitializer;
import dev.weft.api.DedicatedServerModInitializer;
import dev.weft.api.ModInitializer;

public final class TestEntrypoint implements ModInitializer, ClientModInitializer, DedicatedServerModInitializer {
    public static String calls = "";

    @Override
    public void onInitialize() {
        calls += "main;";
    }

    @Override
    public void onInitializeClient() {
        calls += "client;";
    }

    @Override
    public void onInitializeServer() {
        calls += "server;";
    }
}
