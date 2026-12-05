package dev.weft.loader.mod;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.fabricmc.loader.api.VersionParsingException;
import net.fabricmc.loader.api.metadata.ModDependency.Kind;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

import static dev.weft.loader.mod.ModDiscovery.invalid;
import static dev.weft.loader.mod.ModDiscovery.validPath;

/** Reads Fabric schema 0 and 1 into Weft's launch model without loading any mod classes. */
final class FabricManifest {
    static final String NAME = "fabric.mod.json";
    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_-]{1,63}");
    private static final Pattern LEGACY_PERSON = Pattern.compile("(.*?)(?: <([^<>]+)>)?(?: \\(([^()]+)\\))?");

    private final ModSource source;
    private final JsonObject json;
    private String label;

    private FabricManifest(ModSource source, JsonObject json) {
        this.source = source;
        this.json = json;
        label = source.label() + "!/" + NAME;
    }

    static ModMetadata parse(ModSource source, JsonObject json) {
        return new FabricManifest(source, json).parse();
    }

    private ModMetadata parse() {
        var schemaValue = json.get("schemaVersion");
        int schema = 0;
        if (schemaValue != null) {
            if (!(schemaValue instanceof JsonPrimitive p) || !p.isNumber() || !Set.of("0", "1").contains(p.getAsString())) {
                throw invalid(label, "unsupported schemaVersion; expected 0 or 1");
            }
            schema = schemaValue.getAsInt();
        }
        boolean legacy = schema == 0;
        String id = id(text(json.get("id"), "id"), "id");
        label += " (mod '" + id + "')";
        if (ModDiscovery.BUILTIN_IDS.contains(id)) {
            throw invalid(label, switch (id) {
                case "fabricloader" -> "this is Fabric Loader itself; Weft replaces it, so remove this JAR from the mods folder";
                case "minecraft" -> "this is a Minecraft JAR; remove it from the mods folder";
                case "weft" -> "this is the Weft loader; install it in the launcher profile, not in the mods folder";
                default -> "reserved mod id '" + id + "'";
            });
        }
        String version = text(json.get("version"), "version");
        String name = optionalText(json, "name", id);
        if (name.isEmpty()) {
            name = id;
        }
        String environment = environment(json.get(legacy ? "side" : "environment"), legacy ? "side" : "environment", legacy);

        var requirements = new ArrayList<ModRequirement>();
        var depends = new LinkedHashMap<String, String>();
        var breaks = new LinkedHashMap<String, String>();
        var recommends = new LinkedHashMap<String, String>();
        if (legacy) {
            requirements.addAll(dependencies("requires", Kind.DEPENDS, depends));
            requirements.addAll(dependencies("conflicts", Kind.BREAKS, breaks));
            requirements.addAll(dependencies("recommends", Kind.SUGGESTS, null));
        } else {
            requirements.addAll(dependencies("depends", Kind.DEPENDS, depends));
            requirements.addAll(dependencies("breaks", Kind.BREAKS, breaks));
            requirements.addAll(dependencies("recommends", Kind.RECOMMENDS, recommends));
            requirements.addAll(dependencies("suggests", Kind.SUGGESTS, null));
            requirements.addAll(dependencies("conflicts", Kind.CONFLICTS, null));
        }

        var provides = legacy ? List.<String>of() : array(json.get("provides"), "provides").asList().stream()
                .map(value -> id(text(value, "provides"), "provides")).distinct().toList();
        for (String alias : provides) {
            if (ModDiscovery.BUILTIN_IDS.contains(alias)) {
                throw invalid(label, "reserved alias '" + alias + "' in provides");
            }
        }
        String tweaker = legacy ? null : optionalPath(json, "accessWidener");
        if (!legacy && json.has("classTweaker")) {
            String alternative = optionalPath(json, "classTweaker");
            if (tweaker != null && alternative != null && !tweaker.equals(alternative)) {
                throw invalid(label, "accessWidener and classTweaker refer to different files; declare one tweaker");
            }
            if (alternative != null) {
                tweaker = alternative;
            }
        }

        var mixins = readMixins(legacy);
        var fabric = new FabricMetadata(schema, provides, requirements, entrypoints(legacy),
                legacy ? Map.of() : stringMap(object(json.get("languageAdapters"), "languageAdapters"), "languageAdapters"),
                mixins, optionalText(json, "description", ""), people("authors", legacy), people("contributors", legacy),
                contacts(legacy), texts(json.get("license"), "license"), icons(id, legacy),
                legacy ? new JsonObject() : object(json.get("custom"), "custom"));
        return new ModMetadata(source, id, version, name, environment, Map.of(), mixins.stream().map(FabricMetadata.MixinConfig::path)
                .toList(), depends, breaks, recommends, tweaker, legacy ? List.of() : nestedJars(), List.of(), null, null, fabric);
    }

    private List<ModRequirement> dependencies(String field, Kind kind, Map<String, String> display) {
        var result = new ArrayList<ModRequirement>();
        for (var entry : object(json.get(field), field).entrySet()) {
            String target = entry.getKey();
            // Dependency keys share the Weft ID space, which is slightly less restrictive than Fabric's own IDs.
            if (!ModDiscovery.ID.matcher(target).matches()) {
                throw invalid(label, "invalid dependency id '" + target + "' in " + field);
            }
            String key = field + "." + target;
            if (entry.getValue().isJsonNull()) {
                throw invalid(label, "'" + key + "' must be a version string or array");
            }
            try {
                var requirement = ModRequirement.fabric(kind, target, texts(entry.getValue(), key));
                result.add(requirement);
                if (display != null) {
                    display.put(target, requirement.expression());
                }
            } catch (VersionParsingException e) {
                throw invalid(label, key + ": " + e.getMessage());
            }
        }
        return result;
    }

    private Map<String, List<FabricMetadata.Entry>> entrypoints(boolean legacy) {
        var result = new LinkedHashMap<String, List<FabricMetadata.Entry>>();
        if (legacy) {
            if (json.has("initializer") && json.has("initializers")) {
                throw invalid(label, "use either initializer or initializers, not both");
            }
            var values = json.has("initializer") ? List.of(text(json.get("initializer"), "initializer"))
                    : texts(json.get("initializers"), "initializers");
            if (!values.isEmpty()) {
                result.put("legacy", values.stream().map(value -> new FabricMetadata.Entry("default", value)).toList());
            }
            return result;
        }
        for (var entry : object(json.get("entrypoints"), "entrypoints").entrySet()) {
            var points = new ArrayList<FabricMetadata.Entry>();
            String key = "entrypoints." + entry.getKey();
            for (var value : array(entry.getValue(), key)) {
                if (value instanceof JsonObject object) {
                    points.add(new FabricMetadata.Entry(optionalText(object, "adapter", "default"), text(object.get("value"), key + ".value")));
                } else {
                    points.add(new FabricMetadata.Entry("default", text(value, key)));
                }
            }
            result.put(entry.getKey(), points);
        }
        return result;
    }

    private List<FabricMetadata.MixinConfig> readMixins(boolean legacy) {
        var mixins = new ArrayList<FabricMetadata.MixinConfig>();
        if (legacy) {
            var configs = object(json.get("mixins"), "mixins");
            for (String side : List.of("common", "client", "server")) {
                for (String path : texts(configs.get(side), "mixins." + side)) {
                    mixins.add(new FabricMetadata.MixinConfig(path(path, "mixins." + side), side.equals("common") ? "*" : side));
                }
            }
        } else {
            for (var value : array(json.get("mixins"), "mixins")) {
                if (value instanceof JsonObject config) {
                    mixins.add(new FabricMetadata.MixinConfig(path(text(config.get("config"), "mixins.config"), "mixins.config"),
                            environment(config.get("environment"), "mixins.environment", false)));
                } else {
                    mixins.add(new FabricMetadata.MixinConfig(path(text(value, "mixins"), "mixins"), "*"));
                }
            }
        }
        return mixins;
    }

    private List<String> nestedJars() {
        var jars = new ArrayList<String>();
        for (var value : array(json.get("jars"), "jars")) {
            if (!(value instanceof JsonObject jar)) {
                throw invalid(label, "'jars' must contain objects with a 'file' path");
            }
            String path = path(text(jar.get("file"), "jars.file"), "jars.file");
            if (!path.toLowerCase(Locale.ROOT).endsWith(".jar")) {
                throw invalid(label, "'jars.file' must end in .jar: " + path);
            }
            jars.add(path);
        }
        return jars;
    }

    private List<FabricMetadata.Person> people(String field, boolean legacy) {
        var result = new ArrayList<FabricMetadata.Person>();
        for (var person : array(json.get(field), field)) {
            if (person instanceof JsonObject details) {
                var contact = new LinkedHashMap<>(stringMap(object(details.get("contact"), field + ".contact"), field + ".contact"));
                if (legacy) {
                    for (String key : List.of("email", "website")) {
                        if (details.has(key)) {
                            contact.put(key, text(details.get(key), field + "." + key));
                        }
                    }
                }
                result.add(new FabricMetadata.Person(text(details.get("name"), field + ".name"), contact));
            } else {
                String name = text(person, field);
                var contact = new LinkedHashMap<String, String>();
                var matcher = LEGACY_PERSON.matcher(name);
                if (legacy && matcher.matches()) {
                    name = matcher.group(1);
                    if (matcher.group(2) != null) contact.put("email", matcher.group(2));
                    if (matcher.group(3) != null) contact.put("website", matcher.group(3));
                }
                result.add(new FabricMetadata.Person(name, contact));
            }
        }
        return result;
    }

    private Map<String, String> contacts(boolean legacy) {
        String key = legacy ? "links" : "contact";
        JsonElement value = json.get(key);
        return legacy && value instanceof JsonPrimitive ? Map.of("homepage", text(value, key))
                : stringMap(object(value, key), key);
    }

    private TreeMap<Integer, String> icons(String id, boolean legacy) {
        var result = new TreeMap<Integer, String>();
        if (legacy) {
            result.put(0, "assets/" + id + "/icon.png");
        } else if (json.get("icon") instanceof JsonObject sizes) {
            for (var entry : sizes.entrySet()) {
                try {
                    int size = Integer.parseInt(entry.getKey());
                    if (size <= 0) throw new NumberFormatException();
                    result.put(size, path(text(entry.getValue(), "icon." + size), "icon." + size));
                } catch (NumberFormatException e) {
                    throw invalid(label, "icon sizes must be positive integers, got '" + entry.getKey() + "'");
                }
            }
            if (result.isEmpty()) throw invalid(label, "icon size map must not be empty");
        } else if (json.has("icon")) {
            result.put(0, path(text(json.get("icon"), "icon"), "icon"));
        }
        return result;
    }

    private String environment(JsonElement value, String field, boolean legacy) {
        if (value == null) return "*";
        String environment = text(value, field);
        if (environment.equals("universal") && legacy) return "*";
        if (Set.of("*", "client", "server").contains(environment)) return environment;
        throw invalid(label, "'" + field + "' must be '*', 'client', or 'server'");
    }

    private String id(String value, String field) {
        if (!ID.matcher(value).matches()) {
            throw invalid(label, "invalid '" + field + "' id '" + value + "'; expected [a-z][a-z0-9_-]{1,63}");
        }
        return value;
    }

    private String optionalPath(JsonObject object, String field) {
        var value = object.get(field);
        return value == null || value.isJsonNull() ? null : path(text(value, field), field);
    }

    private String path(String value, String field) {
        if (!validPath(value)) throw invalid(label, "'" + field + "' must be a relative resource path, got '" + value + "'");
        return value;
    }

    private Map<String, String> stringMap(JsonObject object, String key) {
        var map = new LinkedHashMap<String, String>();
        object.entrySet().forEach(entry -> map.put(entry.getKey(), string(entry.getValue(), key + "." + entry.getKey())));
        return map;
    }

    private List<String> texts(JsonElement value, String field) {
        if (value == null || value.isJsonNull()) return List.of();
        if (value instanceof JsonArray list) return list.asList().stream().map(element -> string(element, field)).toList();
        return List.of(string(value, field));
    }

    private JsonObject object(JsonElement value, String field) {
        if (value == null) return new JsonObject();
        if (value instanceof JsonObject object) return object;
        throw invalid(label, "'" + field + "' must be an object");
    }

    private JsonArray array(JsonElement value, String field) {
        if (value == null) return new JsonArray();
        if (value instanceof JsonArray list) return list;
        throw invalid(label, "'" + field + "' must be an array");
    }

    private String optionalText(JsonObject object, String field, String fallback) {
        return object.has(field) ? string(object.get(field), field) : fallback;
    }

    private String text(JsonElement value, String field) {
        String string = string(value, field);
        if (string.isBlank()) throw invalid(label, "'" + field + "' must not be blank");
        return string;
    }

    private String string(JsonElement value, String field) {
        if (value instanceof JsonPrimitive p && p.isString()) return p.getAsString();
        throw invalid(label, "'" + field + "' must be a string");
    }
}
