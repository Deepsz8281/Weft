package dev.weft.api.event;

import dev.weft.impl.event.ArrayBackedEvent;

import java.util.function.Function;

/** Creates typed events without reflective listener invocation. */
public final class EventFactory {
    private EventFactory() {}

    /**
     * Creates an event whose invoker is built from a fresh, ordered array at registration time.
     * The factory is also called with an empty array; do not modify the array or register from
     * inside the factory. The factory determines dispatch, short-circuiting, and return values.
     */
    public static <T> Event<T> createArrayBacked(Class<T> listenerType, Function<T[], T> invokerFactory) {
        return new ArrayBackedEvent<>(listenerType, invokerFactory);
    }
}
