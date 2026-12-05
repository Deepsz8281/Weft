package dev.weft.impl.networking;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class NegotiationTest {
    @Test
    void advertisementRoundTripsAndOnlyFirstOfferCountsForEachNegotiation() {
        var channels = Set.of(id("pong"), id("second"));
        var offer = new Negotiation.Advertisement(channels);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            Negotiation.CODEC.encode(buffer, offer);
            assertEquals(offer, Negotiation.CODEC.decode(buffer));
            assertFalse(buffer.isReadable());

            buffer.clear();
            buffer.writeVarInt(2);
            buffer.writeUtf("probe:pong");
            buffer.writeUtf("probe:pong");
            assertThrows(DecoderException.class, () -> Negotiation.CODEC.decode(buffer));
        } finally {
            buffer.release();
        }

        var state = new Negotiation.State();
        assertFalse(state.knows(id("pong")));
        assertTrue(state.receive(offer));
        assertTrue(state.knows(id("pong")));
        assertFalse(state.receive(new Negotiation.Advertisement(Set.of())));
        assertTrue(state.knows(id("pong")));
        state.begin();
        assertFalse(state.knows(id("pong")));
        state.finish();
        assertFalse(state.receive(offer));
    }

    @Test
    void aRequiredReceiverRejectsAnUnadvertisedPeerButAcceptsTheMatchingOffer() {
        PlayChannels.S2C.registerType(Required.TYPE, StreamCodec.unit(new Required()));
        var reason = Component.literal("Install the test mod");
        Negotiation.requireClientReceiver(Required.TYPE, reason);
        var peer = new Negotiation.State();
        assertSame(reason, Negotiation.missingRequirement(peer));
        assertTrue(peer.receive(new Negotiation.Advertisement(Set.of(Required.TYPE.id()))));
        assertNull(Negotiation.missingRequirement(peer));
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath("probe", path); }

    private record Required() implements CustomPacketPayload {
        private static final Type<Required> TYPE = new Type<>(id("required"));
        @Override public Type<Required> type() { return TYPE; }
    }
}
