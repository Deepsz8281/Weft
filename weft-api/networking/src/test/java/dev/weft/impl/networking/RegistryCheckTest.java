package dev.weft.impl.networking;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RegistryCheckTest {
    private static final Identifier ITEMS = Identifier.withDefaultNamespace("item");
    private static final Identifier BLOCKS = Identifier.withDefaultNamespace("block");

    @Test
    void fingerprintRoundTrips() {
        var value = fingerprint(Map.of("alpha", "1.0.0", "beta", "2.0.0"), Map.of(ITEMS, new RegistryCheck.Entries(3, 42L)));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            RegistryCheck.CODEC.encode(buffer, value);
            assertEquals(value, RegistryCheck.CODEC.decode(buffer));
            assertFalse(buffer.isReadable());

            buffer.clear();
            buffer.writeVarInt(-1);
            assertThrows(DecoderException.class, () -> RegistryCheck.CODEC.decode(buffer));
        } finally {
            buffer.release();
        }
    }

    @Test
    void matchingRegistriesPassEvenWithDifferentModVersions() {
        var registries = Map.of(ITEMS, new RegistryCheck.Entries(3, 42L));
        assertNull(RegistryCheck.compare(fingerprint(Map.of("alpha", "1.0.0"), registries),
                fingerprint(Map.of("alpha", "1.0.1", "clientside", "1.0"), registries)));
    }

    @Test
    void namesMissingExtraAndMismatchedMods() {
        var server = fingerprint(Map.of("alpha", "1.0.0", "beta", "2.0.0"), Map.of(ITEMS, new RegistryCheck.Entries(5, 1L)));
        var client = fingerprint(Map.of("alpha", "1.1.0", "gamma", "3.0.0"), Map.of(ITEMS, new RegistryCheck.Entries(4, 2L)));
        assertEquals("""
                Your mods do not match this server.
                Install: beta 2.0.0
                Remove: gamma 3.0.0
                Use the server's version of: alpha (server 1.0.0, you 1.1.0)""",
                RegistryCheck.compare(server, client).getString());
    }

    @Test
    void namesDifferingRegistriesWhenModsLookTheSame() {
        var server = fingerprint(Map.of("alpha", "1.0.0"), Map.of(ITEMS, new RegistryCheck.Entries(5, 1L), BLOCKS, new RegistryCheck.Entries(2, 9L)));
        var client = fingerprint(Map.of("alpha", "1.0.0"), Map.of(ITEMS, new RegistryCheck.Entries(5, 1L)));
        assertEquals("""
                Your mods do not match this server.
                Registry contents differ in: minecraft:block (server 2, you 0 modded entries)""",
                RegistryCheck.compare(server, client).getString());
    }

    @Test
    void onlyTheFirstFingerprintCountsPerNegotiation() {
        var state = new Negotiation.State();
        var first = fingerprint(Map.of(), Map.of());
        assertTrue(state.receive(first));
        assertFalse(state.receive(fingerprint(Map.of("x1", "1"), Map.of())));
        assertSame(first, state.fingerprint());
        state.begin();
        assertNull(state.fingerprint());
        state.finish();
        assertFalse(state.receive(first));
    }

    private static RegistryCheck.Fingerprint fingerprint(Map<String, String> mods, Map<Identifier, RegistryCheck.Entries> registries) {
        return new RegistryCheck.Fingerprint(mods, registries);
    }
}
