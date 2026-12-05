package migration.fabric;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagFile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.storage.loot.LootTable;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

final class MigrationCommon {
    // measure: context
    static void describe() {
        var loader = FabricLoader.getInstance();
        var mod = loader.getModContainer("demo").orElseThrow().getMetadata();
        var id = Identifier.fromNamespaceAndPath(mod.getId(), "ruby");
        System.out.println(mod.getName() + " " + id + " " + loader.getGameDir() + " " + loader.getEnvironmentType());
    }
    // end measure

    // measure: item
    static Item item() {
        var id = Identifier.fromNamespaceAndPath("demo", "ruby");
        var key = ResourceKey.create(Registries.ITEM, id);
        var ruby = Registry.register(BuiltInRegistries.ITEM, id, new Item(new Item.Properties().setId(key)));
        var tab = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("ingredients"));
        CreativeModeTabEvents.modifyOutputEvent(tab).register(output -> output.accept(ruby));
        return ruby;
    }
    // end measure

    // measure: event
    static AutoCloseable watch(Runnable report) {
        var watching = new AtomicBoolean(true);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (watching.get()) report.run();
        });
        return () -> watching.set(false);
    }
    // end measure

    // measure: networking
    record Pulse(int value) implements CustomPacketPayload {
        static final Type<Pulse> TYPE = new Type<>(Identifier.fromNamespaceAndPath("demo", "pulse"));
        static final StreamCodec<? super RegistryFriendlyByteBuf, Pulse> CODEC = ByteBufCodecs.VAR_INT.map(Pulse::new, Pulse::value);
        @Override public Type<Pulse> type() { return TYPE; }
    }

    static void registerWire() {
        PayloadTypeRegistry.clientboundPlay().register(Pulse.TYPE, Pulse.CODEC);
    }

    static void send(ServerPlayer player, int value) {
        if (ServerPlayNetworking.canSend(player, Pulse.TYPE)) {
            ServerPlayNetworking.send(player, new Pulse(value));
        }
    }
    // end measure

    // measure: config
    record Settings(int intensity) {}
    static final Codec<Settings> SETTINGS = Codec.intRange(1, 99).xmap(Settings::new, Settings::intensity);
    static final Settings DEFAULTS = new Settings(7);

    static Supplier<Settings> config(Logger logger) throws IOException {
        var file = FabricLoader.getInstance().getConfigDir().resolve("demo/settings.json");
        Files.createDirectories(file.getParent());
        var defaults = SETTINGS.encodeStart(JsonOps.INSTANCE, DEFAULTS).getOrThrow();
        try {
            Files.writeString(file, defaults + "\n", StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (FileAlreadyExistsException ignored) {
            // Preserve the user's file.
        }
        var json = new GsonBuilder().setStrictness(Strictness.STRICT).create();
        return new Supplier<>() {
            private Settings last = DEFAULTS;

            @Override public synchronized Settings get() {
                try {
                    var tree = json.fromJson(Files.readString(file), JsonElement.class);
                    if (tree == null) throw new JsonParseException("Empty configuration");
                    last = SETTINGS.parse(JsonOps.INSTANCE, tree).getOrThrow();
                } catch (IOException | JsonParseException | IllegalStateException e) {
                    logger.warn("Invalid config {}, keeping last good value", file, e);
                }
                return last;
            }
        };
    }
    // end measure

    // measure: datagen
    static void datagen(FabricDataGenerator generator, Item ruby, Recipe<?> recipe, LootTable loot) {
        generator.createPack().addProvider((out, registries) -> new DataProvider() {
            @Override public String getName() { return "Ruby resources"; }

            @Override public CompletableFuture<?> run(CachedOutput cache) {
                var root = out.getOutputFolder();
                var tag = new TagFile(List.of(TagEntry.element(BuiltInRegistries.ITEM.getKey(ruby))), false);
                var model = JsonParser.parseString("{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"demo:item/ruby\"}}");
                var definition = JsonParser.parseString("{\"model\":{\"type\":\"minecraft:model\",\"model\":\"demo:item/ruby\"}}");
                var english = JsonParser.parseString("{\"item.demo.ruby\":\"Ruby\"}");
                return registries.thenCompose(lookup -> CompletableFuture.allOf(
                        DataProvider.saveStable(cache, lookup, Recipe.CODEC, recipe, root.resolve("data/demo/recipe/ruby.json")),
                        DataProvider.saveStable(cache, lookup, LootTable.DIRECT_CODEC, loot, root.resolve("data/demo/loot_table/ruby.json")),
                        DataProvider.saveStable(cache, TagFile.CODEC, tag, root.resolve("data/demo/tags/item/rubies.json")),
                        DataProvider.saveStable(cache, model, root.resolve("assets/demo/models/item/ruby.json")),
                        DataProvider.saveStable(cache, definition, root.resolve("assets/demo/items/ruby.json")),
                        DataProvider.saveStable(cache, english, root.resolve("assets/demo/lang/en_us.json"))));
            }
        });
    }
    // end measure
}
