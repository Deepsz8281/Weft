package dev.weft.api.event;

import net.minecraft.resources.Identifier;

/** A thread-safe set of listeners with a typed, array-backed invocation snapshot. */
public interface Event<T> {
    /** The phase used by {@link #register(Object)}. */
    Identifier DEFAULT_PHASE = Identifier.fromNamespaceAndPath("weft", "default");

    /** Returns the current invoker. Fetch it again after registration to observe later changes. */
    T invoker();

    /** Appends a listener to the default phase. */
    default void register(T listener) {
        register(DEFAULT_PHASE, listener);
    }

    /**
     * Appends a listener to a phase, creating it if needed. Listeners within a phase run in
     * registration order among listeners of priority zero. Concurrent changes do not affect an
     * invocation already in progress.
     */
    void register(Identifier phase, T listener);

    /** Adds a removable listener at priority zero in the default phase. */
    default ListenerHandle listen(T listener) {
        return listen(DEFAULT_PHASE, 0, listener);
    }

    /** Adds a removable listener at the given priority in the default phase. */
    default ListenerHandle listen(int priority, T listener) {
        return listen(DEFAULT_PHASE, priority, listener);
    }

    /** Adds a removable listener at priority zero in the given phase. */
    default ListenerHandle listen(Identifier phase, T listener) {
        return listen(phase, 0, listener);
    }

    /**
     * Adds a removable listener. Within its phase, higher priorities run first and ties keep
     * registration order. Phase ordering takes precedence over priority. Changes, including closing
     * the handle, take effect only on invokers fetched after the change.
     *
     * @param phase the listener's phase, created if needed
     * @param priority the order within the phase; zero is the default
     * @param listener the callback of this event's type (including any client or server parameters)
     * @return a handle that removes only this registration
     * @throws UnsupportedOperationException if a custom implementation does not support removable listeners
     */
    default ListenerHandle listen(Identifier phase, int priority, T listener) {
        throw new UnsupportedOperationException("Removable listeners require a Weft array-backed event or equivalent implementation");
    }

    /**
     * Orders {@code before} ahead of {@code after}, creating either phase as needed. Unconstrained
     * phases are selected in creation order. Duplicate edges are ignored; cycles are rejected.
     *
     * @throws IllegalArgumentException if the ordering would introduce a cycle
     */
    void addPhaseOrdering(Identifier before, Identifier after);
}
