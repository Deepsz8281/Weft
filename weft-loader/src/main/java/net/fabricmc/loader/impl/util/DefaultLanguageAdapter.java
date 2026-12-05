package net.fabricmc.loader.impl.util;

import net.fabricmc.loader.api.LanguageAdapter;
import net.fabricmc.loader.api.LanguageAdapterException;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.impl.FabricLoaderImpl;

import java.lang.invoke.MethodHandleProxies;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;

/** Weft's Java adapter for Fabric class, field and method entrypoint definitions. */
public final class DefaultLanguageAdapter implements LanguageAdapter {
    public static final DefaultLanguageAdapter INSTANCE = new DefaultLanguageAdapter();

    private DefaultLanguageAdapter() {}

    @Override
    public <T> T create(ModContainer mod, String value, Class<T> type) throws LanguageAdapterException {
        String[] definition = value.split("::", -1);
        if (definition.length > 2 || Arrays.stream(definition).anyMatch(String::isEmpty)) {
            throw new LanguageAdapterException("Expected a class or Class::member, got '" + value + "'");
        }
        try {
            var owner = Class.forName(definition[0], false, FabricLoaderImpl.INSTANCE.launch().targetLoader());
            if (definition.length == 1) return owner.asSubclass(type).getConstructor().newInstance();
            return member(owner, definition[1], type);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            throw new LanguageAdapterException("Cannot link '" + value + "' in mod '" + mod.getMetadata().getId()
                    + "' as " + type.getName(), e);
        }
    }

    private static <T> T member(Class<?> owner, String name, Class<T> type)
            throws ReflectiveOperationException, LanguageAdapterException {
        Field field = null;
        try {
            field = owner.getDeclaredField(name);
        } catch (NoSuchFieldException ignored) {
        }
        var methods = Arrays.stream(owner.getDeclaredMethods()).filter(method -> method.getName().equals(name)).toList();
        if (methods.size() > 1 || field != null && !methods.isEmpty()) {
            throw new LanguageAdapterException("Ambiguous entrypoint member '" + name + "'; use a unique field or method name");
        }
        if (field != null) {
            if (!Modifier.isStatic(field.getModifiers()) || !type.isAssignableFrom(field.getType())) {
                throw new LanguageAdapterException("Entrypoint field '" + name + "' must be static and implement " + type.getName());
            }
            return type.cast(field.get(null));
        }
        if (methods.isEmpty() || !type.isInterface()) {
            throw new LanguageAdapterException("Expected a method '" + name + "' compatible with functional interface " + type.getName());
        }
        Method method = methods.getFirst();
        var handle = MethodHandles.lookup().unreflect(method);
        if (!Modifier.isStatic(method.getModifiers())) handle = handle.bindTo(owner.getConstructor().newInstance());
        return MethodHandleProxies.asInterfaceInstance(type, handle);
    }
}
