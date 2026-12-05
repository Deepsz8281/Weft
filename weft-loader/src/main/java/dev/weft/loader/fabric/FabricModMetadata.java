package dev.weft.loader.fabric;

import com.google.gson.JsonElement;
import dev.weft.loader.mod.FabricMetadata;
import dev.weft.loader.mod.ModRequirement;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.metadata.ContactInformation;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.fabricmc.loader.api.metadata.ModDependency;
import net.fabricmc.loader.api.metadata.ModEnvironment;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.Person;
import net.fabricmc.loader.api.metadata.version.VersionInterval;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;

import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Implements Fabric's deprecated ModMetadata methods too, because older mods still call them.
@SuppressWarnings("deprecation")
final class FabricModMetadata implements ModMetadata {
    private final String id;
    private final String name;
    private final String type;
    private final Version version;
    private final ModEnvironment environment;
    private final FabricMetadata fabric;
    private final List<ModDependency> dependencies;
    private final Map<String, CustomValue> custom;

    FabricModMetadata(dev.weft.loader.mod.ModMetadata mod) {
        this(mod.id(), mod.name(), mod.fabric() == null ? "weft" : "fabric", mod.version(), mod.environment(),
                mod.fabric(), mod.requirements());
    }

    FabricModMetadata(String id, String name, String version) {
        this(id, name, "builtin", version, "*", null, List.of());
    }

    private FabricModMetadata(String id, String name, String type, String version, String environment,
                              FabricMetadata fabric, List<ModRequirement> requirements) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.version = ModRequirement.parseVersion(version);
        this.environment = switch (environment) {
            case "client" -> ModEnvironment.CLIENT;
            case "server" -> ModEnvironment.SERVER;
            default -> ModEnvironment.UNIVERSAL;
        };
        this.fabric = fabric;
        dependencies = requirements.stream().<ModDependency>map(Dependency::new).toList();
        custom = fabric == null ? Map.of() : objectValue(fabric.custom());
    }

    @Override public String getType() { return type; }
    @Override public String getId() { return id; }
    @Override public Collection<String> getProvides() { return fabric == null ? List.of() : fabric.provides(); }
    @Override public Version getVersion() { return version; }
    @Override public ModEnvironment getEnvironment() { return environment; }
    @Override public Collection<ModDependency> getDependencies() { return dependencies; }
    @Override public String getName() { return name; }
    @Override public String getDescription() { return fabric == null ? "" : fabric.description(); }
    @Override public Collection<Person> getAuthors() { return fabric == null ? List.of() : people(fabric.authors()); }
    @Override public Collection<Person> getContributors() { return fabric == null ? List.of() : people(fabric.contributors()); }
    @Override public ContactInformation getContact() { return fabric == null ? ContactInformation.EMPTY : new Contacts(fabric.contact()); }
    @Override public Collection<String> getLicense() { return fabric == null ? List.of() : fabric.licenses(); }
    @Override public boolean containsCustomValue(String key) { return custom.containsKey(key); }
    @Override public CustomValue getCustomValue(String key) { return custom.get(key); }
    @Override public Map<String, CustomValue> getCustomValues() { return custom; }
    @Override public boolean containsCustomElement(String key) { return containsCustomValue(key); }

    @Override
    public Optional<String> getIconPath(int size) {
        if (fabric == null || fabric.icons().isEmpty()) return Optional.empty();
        var icon = fabric.icons().ceilingEntry(size);
        return Optional.of((icon == null ? fabric.icons().lastEntry() : icon).getValue());
    }

    private static List<Person> people(List<FabricMetadata.Person> people) {
        return people.stream().<Person>map(person -> new ModPerson(person.name(), new Contacts(person.contact()))).toList();
    }

    private record ModPerson(String getName, ContactInformation getContact) implements Person {}

    private record Contacts(Map<String, String> asMap) implements ContactInformation {
        @Override public Optional<String> get(String key) { return Optional.ofNullable(asMap.get(key)); }
    }

    private record Dependency(ModRequirement requirement) implements ModDependency {
        @Override public Kind getKind() { return requirement.kind(); }
        @Override public String getModId() { return requirement.id(); }
        @Override public boolean matches(Version version) { return requirement.matches(version); }
        @Override public Collection<VersionPredicate> getVersionRequirements() { return requirement.predicates(); }

        @Override
        public List<VersionInterval> getVersionIntervals() {
            return requirement.versionIntervals();
        }
    }

    private static Map<String, CustomValue> objectValue(com.google.gson.JsonObject json) {
        var result = new LinkedHashMap<String, CustomValue>();
        json.entrySet().forEach(entry -> result.put(entry.getKey(), value(entry.getValue())));
        return Collections.unmodifiableMap(result);
    }

    private static CustomValue value(JsonElement json) {
        if (json.isJsonNull()) return new Scalar(CustomValue.CvType.NULL, null);
        if (json.isJsonObject()) return new ObjectValue(objectValue(json.getAsJsonObject()));
        if (json.isJsonArray()) return new ArrayValue(json.getAsJsonArray().asList().stream().map(FabricModMetadata::value).toList());
        var primitive = json.getAsJsonPrimitive();
        if (primitive.isString()) return new Scalar(CustomValue.CvType.STRING, primitive.getAsString());
        if (primitive.isNumber()) return new Scalar(CustomValue.CvType.NUMBER, primitive.getAsNumber());
        return new Scalar(CustomValue.CvType.BOOLEAN, primitive.getAsBoolean());
    }

    private abstract static class Value implements CustomValue {
        @Override public CvObject getAsObject() { return as(CvType.OBJECT, CvObject.class, this); }
        @Override public CvArray getAsArray() { return as(CvType.ARRAY, CvArray.class, this); }
        @Override public String getAsString() { return as(CvType.STRING, String.class, scalar()); }
        @Override public Number getAsNumber() { return as(CvType.NUMBER, Number.class, scalar()); }
        @Override public boolean getAsBoolean() { return as(CvType.BOOLEAN, Boolean.class, scalar()); }

        private Object scalar() { return this instanceof Scalar value ? value.value : null; }

        private <T> T as(CvType expected, Class<T> type, Object value) {
            if (getType() != expected) throw new ClassCastException("Custom metadata value is " + getType() + ", not " + expected);
            return type.cast(value);
        }
    }

    private static final class Scalar extends Value {
        private final CvType type;
        private final Object value;

        private Scalar(CvType type, Object value) {
            this.type = type;
            this.value = value;
        }

        @Override public CvType getType() { return type; }
    }

    private static final class ObjectValue extends Value implements CustomValue.CvObject {
        private final Map<String, CustomValue> values;

        private ObjectValue(Map<String, CustomValue> values) { this.values = values; }
        @Override public CvType getType() { return CvType.OBJECT; }
        @Override public int size() { return values.size(); }
        @Override public boolean containsKey(String key) { return values.containsKey(key); }
        @Override public CustomValue get(String key) { return values.get(key); }
        @Override public Iterator<Map.Entry<String, CustomValue>> iterator() { return values.entrySet().iterator(); }
    }

    private static final class ArrayValue extends Value implements CustomValue.CvArray {
        private final List<CustomValue> values;

        private ArrayValue(List<CustomValue> values) { this.values = values; }
        @Override public CvType getType() { return CvType.ARRAY; }
        @Override public int size() { return values.size(); }
        @Override public CustomValue get(int index) { return values.get(index); }
        @Override public Iterator<CustomValue> iterator() { return values.iterator(); }
    }
}
