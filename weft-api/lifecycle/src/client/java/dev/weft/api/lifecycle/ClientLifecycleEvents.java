package dev.weft.api.lifecycle;

import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.client.Minecraft;

/** Physical-client lifecycle hooks. Register from the client initializer only. */
public final class ClientLifecycleEvents {
    /** After initial game loading and the initial screen selection. */
    public static final Event<Callback> CLIENT_STARTED = event();
    /** Before the client closes its resources. */
    public static final Event<Callback> CLIENT_STOPPING = event();

    private ClientLifecycleEvents() {}

    private static Event<Callback> event() {
        return EventFactory.createArrayBacked(Callback.class, listeners -> client -> {
            for (var listener : listeners) listener.onClient(client);
        });
    }

    /** Receives the Minecraft client on its main thread. */
    @FunctionalInterface public interface Callback {
        /** Handles the lifecycle event. */
        void onClient(Minecraft client);
    }
}
