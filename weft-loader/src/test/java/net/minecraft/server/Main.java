package net.minecraft.server;

import net.minecraft.server.dedicated.DedicatedServer;

import java.util.Arrays;

public final class Main {
    public static void main(String[] args) {
        System.out.println("fixture: arguments " + Arrays.toString(args));
        Bootstrap.bootStrap();
        Bootstrap.validate();
        new Thread(() -> {
            var server = new DedicatedServer();
            server.start();
            server.start();
        }, "Server thread").start();
    }
}
