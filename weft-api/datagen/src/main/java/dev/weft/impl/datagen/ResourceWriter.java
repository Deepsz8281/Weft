package dev.weft.impl.datagen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import dev.weft.api.datagen.DataOutput;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagFile;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.storage.loot.LootTable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Supplier;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

final class ResourceWriter implements DataOutput {
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create();
    private final String namespace;
    private final Supplier<HolderLookup.Provider> lookup;
    private final Map<String, JsonElement> files = new TreeMap<>();
    private final Map<String, JsonObject> languages = new TreeMap<>();
    private HolderLookup.Provider registries;

    ResourceWriter(String namespace, Supplier<HolderLookup.Provider> lookup) {
        this.namespace = namespace;
        this.lookup = lookup;
    }

    @Override public String namespace() { return namespace; }

    @Override public HolderLookup.Provider registries() {
        if (registries == null) registries = lookup.get();
        return registries;
    }

    @Override public void recipe(String path, Recipe<?> recipe) {
        encode(data("recipe", path), Recipe.CODEC, registries().createSerializationContext(JsonOps.INSTANCE), recipe);
    }

    @Override public void lootTable(String path, LootTable table) {
        encode(data("loot_table", path), LootTable.DIRECT_CODEC, registries().createSerializationContext(JsonOps.INSTANCE), table);
    }

    @Override public <T> void tag(TagKey<T> key, boolean replace, TagEntry... entries) {
        var id = key.location();
        if (!namespace.equals(id.getNamespace())) throw new IllegalArgumentException("Tag " + id + " does not belong to " + namespace);
        encode(data(Registries.tagsDirPath(key.registry()), id.getPath()), TagFile.CODEC, JsonOps.INSTANCE,
                new TagFile(List.of(entries), replace));
    }

    @Override public void generatedItemModel(String path, Identifier texture) {
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:item/generated");
        var textures = new JsonObject();
        textures.addProperty("layer0", texture.toString());
        model.add("textures", textures);
        var definition = new JsonObject();
        var reference = new JsonObject();
        reference.addProperty("type", "minecraft:model");
        reference.addProperty("model", namespace + ":item/" + path);
        definition.add("model", reference);
        itemModel(path, model, definition);
    }

    @Override public void itemModel(String path, JsonObject model, JsonObject definition) {
        String asset = "assets/" + namespace + "/";
        String fileName = checkedPath(path) + ".json";
        add(asset + "models/item/" + fileName, model.deepCopy());
        add(asset + "items/" + fileName, definition.deepCopy());
    }

    @Override public void translation(String locale, String key, String value) {
        if (!locale.matches("[a-z0-9_]+") || key.isBlank()) throw new IllegalArgumentException("Invalid translation: " + locale + "/" + key);
        var trans = languages.computeIfAbsent(locale, ignored -> new JsonObject());
        if (trans.has(key)) throw new IllegalArgumentException("Duplicate translation " + locale + ": " + key);
        trans.addProperty(key, Objects.requireNonNull(value, "translation"));
    }

    private String data(String type, String path) {
        return "data/" + namespace + "/" + checkedPath(type) + "/" + checkedPath(path) + ".json";
    }

    private String checkedPath(String path) {
        id(path); // Validate as an official Minecraft resource path first.
        for (String part : path.split("/", -1)) {
            if (part.isEmpty() || part.endsWith(".")) throw new IllegalArgumentException("Invalid generated resource path: " + path);
        }
        return path;
    }

    private <T> void encode(String path, Codec<T> codec, DynamicOps<JsonElement> ops, T value) {
        add(path, codec.encodeStart(ops, value).getOrThrow(error -> new IllegalArgumentException("Cannot generate " + path + ": " + error)));
    }

    private void add(String path, JsonElement value) {
        if (files.putIfAbsent(path, value) != null) throw new IllegalArgumentException("Duplicate generated resource: " + path);
    }

    int write(Path output) throws IOException {
        var all = new TreeMap<>(files);
        languages.forEach((locale, translations) -> all.put("assets/" + namespace + "/lang/" + locale + ".json", translations));
        Path root = Files.createDirectories(output).toRealPath();
        for (var entry : all.entrySet()) {
            Path file = root.resolve(entry.getKey());
            Path dir = root;
            for (Path part : root.relativize(file.getParent())) {
                dir = dir.resolve(part);
                if (!Files.isDirectory(dir, NOFOLLOW_LINKS)) Files.createDirectory(dir);
            }
            String text = JSON.toJson(entry.getValue()) + "\n";
            if (Files.exists(file, NOFOLLOW_LINKS)) {
                if (!Files.isRegularFile(file, NOFOLLOW_LINKS)) throw new IOException("Not a regular generated file: " + file);
                if (text.equals(Files.readString(file))) continue;
            }
            Path staged = Files.createTempFile(dir, ".weft-", ".json.tmp");
            try {
                Files.writeString(staged, text);
                Files.move(staged, file, REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(staged);
            }
        }
        return all.size();
    }
}
