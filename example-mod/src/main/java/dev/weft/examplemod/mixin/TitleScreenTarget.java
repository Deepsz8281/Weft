package dev.weft.examplemod.mixin;

final class TitleScreenTarget {
    private TitleScreenTarget() {}

    // Verified with javap against Mojang's 26.1.2 client JAR; see "Verify the Mixin targets" in README.md.
    static final String CLASS = "net.minecraft.client.gui.screens.TitleScreen";
    static final String METHOD = "added";
    static final String DESCRIPTOR = "()V";
}
