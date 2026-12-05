package dev.weft.impl.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class KeyMappings {
    private static final Map<String, KeyMapping> MAPPINGS = new LinkedHashMap<>();
    private static boolean installed;

    private KeyMappings() {}

    public static synchronized KeyMapping.Category registerCategory(Identifier id) {
        checkOpen();
        return KeyMapping.Category.register(Objects.requireNonNull(id, "category ID"));
    }

    public static synchronized KeyMapping register(Identifier id, InputConstants.Type type, int key, KeyMapping.Category category) {
        checkOpen();
        if (id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE)) throw new IllegalArgumentException("Use a mod namespace for key mapping " + id);
        String name = id.toLanguageKey("key");
        if (MAPPINGS.containsKey(name)) throw new IllegalArgumentException("Duplicate key mapping " + name);
        var mapping = new KeyMapping(name, Objects.requireNonNull(type, "key type"), key, Objects.requireNonNull(category, "key category"));
        MAPPINGS.put(name, mapping);
        return mapping;
    }

    public static synchronized KeyMapping[] append(KeyMapping[] vanilla) {
        installed = true;
        if (MAPPINGS.isEmpty()) return vanilla;
        var result = Arrays.copyOf(vanilla, vanilla.length + MAPPINGS.size());
        int index = vanilla.length;
        for (var mapping : MAPPINGS.values()) result[index++] = mapping;
        return result;
    }

    private static void checkOpen() {
        if (installed) throw new IllegalStateException("Options are already loaded; register key mappings in onInitializeClient");
    }
}
