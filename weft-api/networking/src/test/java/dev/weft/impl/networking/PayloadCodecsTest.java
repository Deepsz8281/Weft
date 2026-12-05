package dev.weft.impl.networking;

import dev.weft.api.networking.DispatchThread;
import dev.weft.api.networking.RecordPayload;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.CommonPacketTypes;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class PayloadCodecsTest {
    @Test
    void sameVanillaCodecFieldDispatchesDifferentlyInConfigurationAndPlay() {
        PlayChannels.C2S.registerType(Ping.TYPE, ByteBufCodecs.VAR_INT.map(Ping::new, Ping::value));
        var play = serverbound(ConnectionProtocol.PLAY);
        var configuration = serverbound(ConnectionProtocol.CONFIGURATION);
        var advertisement = new Negotiation.Advertisement(Set.of(Ping.TYPE.id()));
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            var ping = new ServerboundCustomPayloadPacket(new Ping(37));
            play.encode(buffer, ping);
            assertEquals(ping, play.decode(buffer));
            buffer.readerIndex(0);
            var discardedPing = assertInstanceOf(DiscardedPayload.class, configuration.decode(buffer).payload());
            assertEquals(Ping.TYPE.id(), discardedPing.id());
            assertFalse(buffer.isReadable());

            buffer.clear();
            var hello = new ServerboundCustomPayloadPacket(advertisement);
            configuration.encode(buffer, hello);
            assertEquals(hello, configuration.decode(buffer));
            buffer.readerIndex(0);
            var discardedHello = assertInstanceOf(DiscardedPayload.class, play.decode(buffer).payload());
            assertEquals(Negotiation.TYPE.id(), discardedHello.id());
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
    }

    @Test
    void keepsVanillaUnknownPayloadBehaviorAndChecksCodecConsumption() {
        var types = new PlayChannels.Types("test");
        types.registerType(Ping.TYPE, ByteBufCodecs.VAR_INT.map(Ping::new, Ping::value));
        var codec = PayloadCodecs.wrap(ServerboundCustomPayloadPacket.STREAM_CODEC, types, 32767,
                ServerboundCustomPayloadPacket::new, ServerboundCustomPayloadPacket::payload);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            var unknown = Identifier.fromNamespaceAndPath("probe", "unknown");
            buffer.writeIdentifier(unknown).writeByte(1);
            assertEquals(unknown, assertInstanceOf(DiscardedPayload.class, codec.decode(buffer).payload()).id());
            assertFalse(buffer.isReadable());

            buffer.clear();
            codec.encode(buffer, new ServerboundCustomPayloadPacket(new Ping(12)));
            buffer.writeByte(1);
            var error = assertThrows(DecoderException.class, () -> codec.decode(buffer));
            assertTrue(error.getMessage().contains("left unread bytes"));
        } finally {
            buffer.release();
        }
    }

    @Test void recordChannelDecodesTheDeclaredWireFormatAndDeliversThePlainRecord() {
        record Count(int amount) {}
        var id = Identifier.fromNamespaceAndPath("probe", "record_count");
        var format = ByteBufCodecs.VAR_INT.map(Count::new, Count::amount);
        var channel = RecordPayload.toServer(id, format);
        var received = new AtomicReference<Count>();
        channel.receive((value, server, player) -> received.set(value));
        assertThrows(IllegalArgumentException.class, () -> RecordPayload.toServer(id, format));
        assertEquals(id, RecordPayload.toClient(id, format).id()); // separate Play directions
        var codec = serverbound(ConnectionProtocol.PLAY);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            buffer.writeIdentifier(id).writeVarInt(513);
            var bytes = buffer.copy();
            try {
                var packet = codec.decode(buffer);
                assertFalse(buffer.isReadable());
                assertEquals(id, packet.payload().type().id());
                var receiver = PlayChannels.C2S.receivers.get(packet.payload());
                assertEquals(DispatchThread.MAIN, receiver.thread());
                receiver.receiver().receive(packet.payload(), null, null);
                assertEquals(new Count(513), received.get());
                buffer.clear();
                codec.encode(buffer, packet);
                assertEquals(bytes, buffer);
            } finally {
                bytes.release();
            }
        } finally {
            buffer.release();
        }
    }

    @SuppressWarnings("unchecked")
    private static StreamCodec<FriendlyByteBuf, ServerboundCustomPayloadPacket> serverbound(ConnectionProtocol protocol) {
        return (StreamCodec<FriendlyByteBuf, ServerboundCustomPayloadPacket>) PayloadCodecs.wrap(
                protocol, CommonPacketTypes.SERVERBOUND_CUSTOM_PAYLOAD, ServerboundCustomPayloadPacket.STREAM_CODEC);
    }

    private record Ping(int value) implements CustomPacketPayload {
        private static final Type<Ping> TYPE = new Type<>(Identifier.fromNamespaceAndPath("probe", "ping"));
        @Override public Type<Ping> type() { return TYPE; }
    }
}
