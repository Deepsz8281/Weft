package dev.weft.impl.networking;

import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketType;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.CommonPacketTypes;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.function.Function;

public final class PayloadCodecs {
    private static final int C2S_LIMIT = 32_767;
    private static final int S2C_LIMIT = 1_048_576;

    private PayloadCodecs() {}

    @SuppressWarnings("unchecked")
    public static StreamCodec<?, ?> wrap(ConnectionProtocol protocol, PacketType<?> packetType, StreamCodec<?, ?> vanilla) {
        if (protocol != ConnectionProtocol.PLAY && protocol != ConnectionProtocol.CONFIGURATION) return vanilla;
        PlayChannels.Types c2s = protocol == ConnectionProtocol.PLAY ? PlayChannels.C2S : null;
        PlayChannels.Types s2c = protocol == ConnectionProtocol.PLAY ? PlayChannels.S2C : null;
        if (packetType.equals(CommonPacketTypes.SERVERBOUND_CUSTOM_PAYLOAD)) {
            return wrap((StreamCodec<FriendlyByteBuf, ServerboundCustomPayloadPacket>) vanilla, c2s, C2S_LIMIT,
                    ServerboundCustomPayloadPacket::new, ServerboundCustomPayloadPacket::payload);
        }
        if (packetType.equals(CommonPacketTypes.CLIENTBOUND_CUSTOM_PAYLOAD)) {
            return wrap((StreamCodec<FriendlyByteBuf, ClientboundCustomPayloadPacket>) vanilla, s2c, S2C_LIMIT,
                    ClientboundCustomPayloadPacket::new, ClientboundCustomPayloadPacket::payload);
        }
        return vanilla;
    }

    static <P> StreamCodec<FriendlyByteBuf, P> wrap(StreamCodec<FriendlyByteBuf, P> vanilla, PlayChannels.Types channels, int limit,
                                                    Function<CustomPacketPayload, P> packet, Function<P, CustomPacketPayload> unwrap) {
        return new StreamCodec<>() {
            @Override public P decode(FriendlyByteBuf input) {
                int start = input.readerIndex();
                Identifier id = input.readIdentifier();
                if (channels == null && id.equals(Negotiation.TYPE.id())) {
                    checkLength(input, id);
                    return checkedPacket(input, id, Negotiation.CODEC.decode(input));
                }
                if (channels == null && id.equals(RegistryCheck.TYPE.id())) {
                    checkLength(input, id);
                    return checkedPacket(input, id, RegistryCheck.CODEC.decode(input));
                }
                var codec = channels == null ? null : channels.codec(id);
                if (codec != null) {
                    checkLength(input, id);
                    return checkedPacket(input, id, codec.decode((RegistryFriendlyByteBuf) input));
                }
                input.readerIndex(start);
                return vanilla.decode(input);
            }

            @Override public void encode(FriendlyByteBuf output, P value) {
                CustomPacketPayload payload = unwrap.apply(value);
                Identifier id = payload.type().id();
                var codec = channels == null ? null : channels.codec(id);
                if (channels == null && payload instanceof Negotiation.Advertisement advertisement) {
                    output.writeIdentifier(id);
                    int start = output.writerIndex();
                    Negotiation.CODEC.encode(output, advertisement);
                    checkWritten(output, start, id);
                } else if (channels == null && payload instanceof RegistryCheck.Fingerprint fingerprint) {
                    output.writeIdentifier(id);
                    int start = output.writerIndex();
                    RegistryCheck.CODEC.encode(output, fingerprint);
                    checkWritten(output, start, id);
                } else if (codec != null) {
                    output.writeIdentifier(id);
                    int start = output.writerIndex();
                    encodePlay(codec, (RegistryFriendlyByteBuf) output, payload);
                    checkWritten(output, start, id);
                } else {
                    vanilla.encode(output, value);
                }
            }

            private void checkLength(FriendlyByteBuf input, Identifier id) {
                if (input.readableBytes() > limit) throw new DecoderException("Weft payload exceeds " + limit + " bytes: " + id);
            }

            private void checkWritten(FriendlyByteBuf output, int start, Identifier id) {
                if (output.writerIndex() - start > limit) throw new EncoderException("Weft payload exceeds " + limit + " bytes: " + id);
            }

            private P checkedPacket(FriendlyByteBuf input, Identifier id, CustomPacketPayload payload) {
                if (input.isReadable() || !id.equals(payload.type().id())) {
                    throw new DecoderException("Weft codec returned the wrong type or left unread bytes: " + id);
                }
                return packet.apply(payload);
            }
        };
    }

    @SuppressWarnings("unchecked")
    private static void encodePlay(StreamCodec<? super RegistryFriendlyByteBuf, ? extends CustomPacketPayload> codec,
                                   RegistryFriendlyByteBuf buffer, CustomPacketPayload payload) {
        ((StreamCodec<? super RegistryFriendlyByteBuf, CustomPacketPayload>) codec).encode(buffer, payload);
    }
}
