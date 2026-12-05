package dev.weft.impl.networking;

import io.netty.handler.codec.DecoderException;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class Negotiation {
    public static final CustomPacketPayload.Type<Advertisement> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("weft", "play_channels_v1"));
    public static final StreamCodec<FriendlyByteBuf, Advertisement> CODEC = StreamCodec.of(Negotiation::encode, Negotiation::decode);
    private static final Map<Identifier, Component> REQUIRED = new LinkedHashMap<>();

    private Negotiation() {}

    public static State state(Connection connection) { return ((ConnectionState) connection).weft$negotiation(); }

    public static synchronized void requireClientReceiver(CustomPacketPayload.Type<?> type, Component reason) {
        if (PlayChannels.S2C.codec(type.id()) == null) throw new IllegalArgumentException("Missing S2C codec: " + type.id());
        if (REQUIRED.putIfAbsent(type.id(), Objects.requireNonNull(reason, "disconnect reason")) != null) {
            throw new IllegalArgumentException("Duplicate required receiver: " + type.id());
        }
    }

    public static synchronized Component missingRequirement(State state) {
        for (var entry : REQUIRED.entrySet()) {
            if (!state.knows(entry.getKey())) return entry.getValue();
        }
        return null;
    }

    private static void encode(FriendlyByteBuf buffer, Advertisement value) {
        buffer.writeVarInt(value.channels().size());
        value.channels().stream().sorted().forEach(id -> buffer.writeUtf(id.toString(), PlayChannels.MAX_ID_LENGTH));
    }

    private static Advertisement decode(FriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        if (size < 0 || size > PlayChannels.MAX_CHANNELS) throw new DecoderException("Invalid Weft channel count: " + size);
        Set<Identifier> channels = new LinkedHashSet<>();
        for (int i = 0; i < size; i++) {
            var id = Identifier.parse(buffer.readUtf(PlayChannels.MAX_ID_LENGTH));
            if (PlayChannels.isVanillaOrReserved(id) || !channels.add(id)) throw new DecoderException("Invalid or duplicate Weft channel: " + id);
        }
        return new Advertisement(channels);
    }

    public record Advertisement(Set<Identifier> channels) implements CustomPacketPayload {
        public Advertisement {
            channels = Set.copyOf(channels);
            if (channels.size() > PlayChannels.MAX_CHANNELS || channels.stream().anyMatch(id ->
                    PlayChannels.isVanillaOrReserved(id) || id.toString().length() > PlayChannels.MAX_ID_LENGTH)) {
                throw new IllegalArgumentException("Invalid Weft channel advertisement");
            }
        }
        @Override public Type<Advertisement> type() { return TYPE; }
    }

    public static final class State {
        private volatile Set<Identifier> remote = Set.of();
        private volatile RegistryCheck.Fingerprint fingerprint;
        private boolean accepting = true;
        private boolean acceptingFingerprint = true;

        /** The client's registry fingerprint, or {@code null} for a client that did not send one. */
        public RegistryCheck.Fingerprint fingerprint() { return fingerprint; }

        public synchronized boolean receive(RegistryCheck.Fingerprint value) {
            if (!acceptingFingerprint) return false;
            fingerprint = value;
            acceptingFingerprint = false;
            return true;
        }

        public boolean knows(Identifier id) { return remote.contains(id); }

        public synchronized void begin() {
            remote = Set.of();
            fingerprint = null;
            accepting = true;
            acceptingFingerprint = true;
        }

        public synchronized boolean receive(Advertisement advertisement) {
            if (!accepting) return false;
            remote = advertisement.channels();
            accepting = false;
            return true;
        }

        public synchronized void finish() {
            accepting = false;
            acceptingFingerprint = false;
        }
    }
}
