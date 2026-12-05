package dev.weft.loader.fabric;

import net.fabricmc.loader.api.ObjectShare;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;

final class FabricObjectShare implements ObjectShare {
    private final Map<String, Object> values = new HashMap<>();
    private final Map<String, List<BiConsumer<String, Object>>> waiters = new HashMap<>();

    @Override public synchronized Object get(String key) { return values.get(checkKey(key)); }
    @Override public synchronized Object remove(String key) { return values.remove(checkKey(key)); }

    @Override
    public void whenAvailable(String key, BiConsumer<String, Object> callback) {
        checkKey(key);
        Objects.requireNonNull(callback);
        Object value;
        synchronized (this) {
            value = values.get(key);
            if (value == null) {
                waiters.computeIfAbsent(key, ignored -> new ArrayList<>()).add(callback);
                return;
            }
        }
        callback.accept(key, value);
    }

    @Override public Object put(String key, Object value) { return publish(key, value, false); }
    @Override public Object putIfAbsent(String key, Object value) { return publish(key, value, true); }

    private Object publish(String key, Object value, boolean ifAbsent) {
        checkKey(key);
        Objects.requireNonNull(value);
        Object old;
        List<BiConsumer<String, Object>> notify;
        synchronized (this) {
            old = ifAbsent ? values.putIfAbsent(key, value) : values.put(key, value);
            notify = old == null ? waiters.remove(key) : null;
        }
        if (notify != null) notify.forEach(callback -> callback.accept(key, value));
        return old;
    }

    private static String checkKey(String key) {
        int separator = key.indexOf(':');
        if (separator <= 0 || separator == key.length() - 1) {
            throw new IllegalArgumentException("ObjectShare key '" + key + "' must be qualified as <mod-id>:<name>");
        }
        return key;
    }
}
