package dev.weft.api.lifecycle;

import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.server.MinecraftServer;

/** Lifecycle events on the logical server thread, for both dedicated and integrated servers. */
public final class ServerLifecycleEvents {
    /** Before server initialization; levels may not yet exist. */
    public static final Event<Callback> STARTING = event();
    /** After successful initialization and before the first server tick. */
    public static final Event<Callback> STARTED = event();
    /** Before vanilla closes connections and saves levels. */
    public static final Event<Callback> STOPPING = event();
    /** After the base server shutdown returns normally. Do not access live levels or connections here. */
    public static final Event<Callback> STOPPED = event();

    private ServerLifecycleEvents() {}

    private static Event<Callback> event() {
        return EventFactory.createArrayBacked(Callback.class, listeners -> server -> {
            for (var listener : listeners) listener.onServer(server);
        });
    }

    /** Receives the server that reached a lifecycle point. */
    @FunctionalInterface public interface Callback {
        /** Handles the lifecycle event. */
        void onServer(MinecraftServer server);
    }
}
