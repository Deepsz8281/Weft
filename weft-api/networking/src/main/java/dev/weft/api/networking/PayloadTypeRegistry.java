package dev.weft.api.networking;

import dev.weft.impl.networking.PlayChannels;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Registers wire formats for custom Play packets. Register the same codec on both peers before connecting. */
public final class PayloadTypeRegistry {
    private PayloadTypeRegistry() {}

    /** Registers a client-to-server Play payload codec. IDs must be unique in this direction. */
    public static <T extends CustomPacketPayload> void registerPlayC2S(CustomPacketPayload.Type<T> type,
                                                                      StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        PlayChannels.C2S.registerType(type, codec);
    }

    /** Registers a server-to-client Play payload codec. IDs must be unique in this direction. */
    public static <T extends CustomPacketPayload> void registerPlayS2C(CustomPacketPayload.Type<T> type,
                                                                      StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        PlayChannels.S2C.registerType(type, codec);
    }
}
