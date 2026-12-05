package dev.weft.impl.networking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

public final class ClientReceivers {
    public static final PlayChannels.Receivers<Minecraft, ClientPacketListener> S2C = new PlayChannels.Receivers<>(PlayChannels.S2C);

    private ClientReceivers() {}
}
