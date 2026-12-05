package dev.weft.api.lifecycle;

import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** Logical-server tick hooks. Vanilla can skip level ticks while paused or with no players. */
public final class ServerTickEvents {
    /** Before the base server tick. */
    public static final Event<ServerTick> START_SERVER_TICK = serverEvent();
    /** After the base server tick returns normally. */
    public static final Event<ServerTick> END_SERVER_TICK = serverEvent();
    /** Before each server level tick. */
    public static final Event<LevelTick> START_LEVEL_TICK = levelEvent();
    /** After each server level tick returns normally. */
    public static final Event<LevelTick> END_LEVEL_TICK = levelEvent();

    private ServerTickEvents() {}

    private static Event<ServerTick> serverEvent() {
        return EventFactory.createArrayBacked(ServerTick.class, listeners -> server -> {
            for (var listener : listeners) listener.tick(server);
        });
    }

    private static Event<LevelTick> levelEvent() {
        return EventFactory.createArrayBacked(LevelTick.class, listeners -> level -> {
            for (var listener : listeners) listener.tick(level);
        });
    }

    /** Receives the server ticking on this thread. */
    @FunctionalInterface public interface ServerTick {
        /** Handles one server tick boundary. */
        void tick(MinecraftServer server);
    }

    /** Receives a level ticking on the server thread. */
    @FunctionalInterface public interface LevelTick {
        /** Handles one level tick boundary. */
        void tick(ServerLevel level);
    }
}
