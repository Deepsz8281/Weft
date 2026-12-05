package dev.weft.api.lifecycle;

import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/** Physical-client ticks, including when no world is open. */
public final class ClientTickEvents {
    /** Before a client tick. */
    public static final Event<Tick> START_CLIENT_TICK = event();
    /** After a client tick returns normally. */
    public static final Event<Tick> END_CLIENT_TICK = event();
    /** Before a client level tick. Does not fire when vanilla pauses that level. */
    public static final Event<LevelTick> START_LEVEL_TICK = levelEvent();
    /** After a client level tick returns normally. */
    public static final Event<LevelTick> END_LEVEL_TICK = levelEvent();

    private ClientTickEvents() {}

    private static Event<Tick> event() {
        return EventFactory.createArrayBacked(Tick.class, listeners -> client -> {
            for (var listener : listeners) listener.tick(client);
        });
    }

    private static Event<LevelTick> levelEvent() {
        return EventFactory.createArrayBacked(LevelTick.class, listeners -> level -> {
            for (var listener : listeners) listener.tick(level);
        });
    }

    /** Receives a boundary of a Minecraft client tick. */
    @FunctionalInterface public interface Tick {
        /** Handles the tick on the client thread. */
        void tick(Minecraft client);
    }

    /** Receives a boundary of a logical client level tick. */
    @FunctionalInterface public interface LevelTick {
        /** Handles the tick on the client thread. */
        void tick(ClientLevel level);
    }
}
