package dev.weft.loader.mod;

import com.google.gson.JsonObject;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/** Fabric-only manifest data, retained for the runtime API. */
public record FabricMetadata(int schema, List<String> provides, List<ModRequirement> requirements,
                             Map<String, List<Entry>> entrypoints, Map<String, String> languageAdapters,
                             List<MixinConfig> mixins, String description, List<Person> authors,
                             List<Person> contributors, Map<String, String> contact, List<String> licenses,
                             NavigableMap<Integer, String> icons, JsonObject custom) {
    public FabricMetadata {
        provides = List.copyOf(provides);
        requirements = List.copyOf(requirements);
        var entries = new LinkedHashMap<String, List<Entry>>();
        entrypoints.forEach((key, value) -> entries.put(key, List.copyOf(value)));
        entrypoints = Collections.unmodifiableMap(entries);
        languageAdapters = Map.copyOf(languageAdapters);
        mixins = List.copyOf(mixins);
        authors = List.copyOf(authors);
        contributors = List.copyOf(contributors);
        contact = Map.copyOf(contact);
        licenses = List.copyOf(licenses);
        icons = Collections.unmodifiableNavigableMap(new TreeMap<>(icons));
        custom = custom.deepCopy();
    }

    @Override
    public JsonObject custom() {
        return custom.deepCopy();
    }

    public record Person(String name, Map<String, String> contact) {
        public Person {
            contact = Map.copyOf(contact);
        }
    }

    public record Entry(String adapter, String value) {}

    public record MixinConfig(String path, String environment) {}
}
