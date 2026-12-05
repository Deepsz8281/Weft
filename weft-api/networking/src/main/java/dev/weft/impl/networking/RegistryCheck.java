package dev.weft.impl.networking;

import dev.weft.loader.launch.Entrypoints;
import dev.weft.loader.mod.ModMetadata;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Compares the client's built-in registry contents with the server's during Configuration.
 *
 * <p>Built-in registries are synchronized by raw ID, so two peers with different mod sets silently disagree
 * about blocks, items and entity types. A Weft client sends this fingerprint after the channel advertisement;
 * the server disconnects it with a readable list of mod differences when the modded entries differ.
 * Non-Weft clients send nothing and are not checked here.
 */
public final class RegistryCheck {
    public static final CustomPacketPayload.Type<Fingerprint> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("weft", "registry_check_v1"));
    public static final StreamCodec<FriendlyByteBuf, Fingerprint> CODEC = StreamCodec.of(RegistryCheck::encode, RegistryCheck::decode);
    static final int MAX_MODS = 256;
    static final int MAX_REGISTRIES = 256;
    private static final int MAX_TEXT = 128;
    private static final int MAX_LISTED = 8;
    private static volatile Fingerprint local;

    private RegistryCheck() {}

    /** This peer's fingerprint: shared ({@code *}) mods and modded entries of every built-in registry. */
    public static Fingerprint local() {
        var result = local;
        if (result == null) {
            var mods = new TreeMap<String, String>();
            for (ModMetadata mod : Entrypoints.activeMods(RegistryCheck.class)) {
                if (mod.environment().equals("*")) mods.put(mod.id(), clip(mod.version()));
            }
            var registries = new TreeMap<Identifier, Entries>();
            for (Registry<?> registry : BuiltInRegistries.REGISTRY) {
                addRegistry(registry, registries);
            }
            result = local = new Fingerprint(mods, registries);
        }
        return result;
    }

    private static <T> void addRegistry(Registry<T> registry, Map<Identifier, Entries> out) {
        var digest = sha256();
        int count = 0;
        for (int id = 0; id < registry.size(); id++) {
            T value = registry.byId(id);
            Identifier key = value == null ? null : registry.getKey(value);
            if (key == null || key.getNamespace().equals("minecraft")) continue;
            count++;
            digest.update(ByteBuffer.allocate(4).putInt(id).array());
            digest.update(key.toString().getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
        }
        if (count > 0) {
            out.put(registry.key().identifier(), new Entries(count, ByteBuffer.wrap(digest.digest()).getLong()));
        }
    }

    /** Returns a disconnect reason when the client's registries differ from the server's, else {@code null}. */
    public static Component compare(Fingerprint server, Fingerprint client) {
        if (server.registries().equals(client.registries())) return null;
        var missing = new ArrayList<String>();
        var extra = new ArrayList<String>();
        var versions = new ArrayList<String>();
        for (var entry : server.mods().entrySet()) {
            String theirs = client.mods().get(entry.getKey());
            if (theirs == null) missing.add(entry.getKey() + " " + entry.getValue());
            else if (!theirs.equals(entry.getValue())) versions.add(entry.getKey() + " (server " + entry.getValue() + ", you " + theirs + ")");
        }
        for (var entry : client.mods().entrySet()) {
            if (!server.mods().containsKey(entry.getKey())) extra.add(entry.getKey() + " " + entry.getValue());
        }
        var text = new StringBuilder("Your mods do not match this server.");
        list(text, "Install", missing);
        list(text, "Remove", extra);
        list(text, "Use the server's version of", versions);
        if (missing.isEmpty() && extra.isEmpty() && versions.isEmpty()) {
            var differing = new TreeSet<Identifier>();
            differing.addAll(server.registries().keySet());
            differing.addAll(client.registries().keySet());
            differing.removeIf(id -> Objects.equals(server.registries().get(id), client.registries().get(id)));
            var details = new ArrayList<String>();
            for (Identifier id : differing) {
                details.add(id + " (server " + count(server, id) + ", you " + count(client, id) + " modded entries)");
            }
            list(text, "Registry contents differ in", details);
        }
        return Component.literal(text.toString());
    }

    private static int count(Fingerprint fingerprint, Identifier id) {
        var entries = fingerprint.registries().get(id);
        return entries == null ? 0 : entries.count();
    }

    private static void list(StringBuilder text, String label, List<String> items) {
        if (items.isEmpty()) return;
        text.append('\n').append(label).append(": ");
        text.append(String.join(", ", items.subList(0, Math.min(MAX_LISTED, items.size()))));
        if (items.size() > MAX_LISTED) text.append(" and ").append(items.size() - MAX_LISTED).append(" more");
    }

    private static void encode(FriendlyByteBuf buffer, Fingerprint value) {
        buffer.writeVarInt(value.mods().size());
        value.mods().forEach((id, version) -> {
            buffer.writeUtf(id, MAX_TEXT);
            buffer.writeUtf(version, MAX_TEXT);
        });
        buffer.writeVarInt(value.registries().size());
        value.registries().forEach((id, entries) -> {
            buffer.writeUtf(id.toString(), MAX_TEXT);
            buffer.writeVarInt(entries.count());
            buffer.writeLong(entries.hash());
        });
    }

    private static Fingerprint decode(FriendlyByteBuf buffer) {
        int modCount = buffer.readVarInt();
        if (modCount < 0 || modCount > MAX_MODS) throw new DecoderException("Invalid Weft mod count: " + modCount);
        var mods = new TreeMap<String, String>();
        for (int i = 0; i < modCount; i++) {
            if (mods.put(buffer.readUtf(MAX_TEXT), buffer.readUtf(MAX_TEXT)) != null) throw new DecoderException("Duplicate Weft mod");
        }
        int registryCount = buffer.readVarInt();
        if (registryCount < 0 || registryCount > MAX_REGISTRIES) throw new DecoderException("Invalid Weft registry count: " + registryCount);
        var registries = new TreeMap<Identifier, Entries>();
        for (int i = 0; i < registryCount; i++) {
            var id = Identifier.parse(buffer.readUtf(MAX_TEXT));
            int count = buffer.readVarInt();
            if (count <= 0) throw new DecoderException("Invalid Weft registry entry count: " + count);
            if (registries.put(id, new Entries(count, buffer.readLong())) != null) throw new DecoderException("Duplicate Weft registry: " + id);
        }
        return new Fingerprint(mods, registries);
    }

    private static String clip(String text) {
        return text.length() <= MAX_TEXT ? text : text.substring(0, MAX_TEXT);
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Count and hash of a registry's non-{@code minecraft} entries, in raw-ID order. */
    public record Entries(int count, long hash) {}

    public record Fingerprint(Map<String, String> mods, Map<Identifier, Entries> registries) implements CustomPacketPayload {
        public Fingerprint {
            if (mods.size() > MAX_MODS || registries.size() > MAX_REGISTRIES) throw new IllegalArgumentException("Fingerprint too large");
            mods = java.util.Collections.unmodifiableMap(new TreeMap<>(mods));
            registries = java.util.Collections.unmodifiableMap(new TreeMap<>(registries));
        }
        @Override public Type<Fingerprint> type() { return TYPE; }
    }
}
