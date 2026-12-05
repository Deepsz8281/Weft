package dev.weft.api.command;

import com.mojang.brigadier.CommandDispatcher;
import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import net.minecraft.commands.CommandBuildContext;

/**
 * Client-only commands. They run locally, are never sent to the server, and appear in chat suggestions.
 * Use {@link ClientCommands} to report results.
 */
@FunctionalInterface
public interface ClientCommandRegistrationCallback {
    /** Fires on the client thread each time the client receives the server's command tree (on join and on reload). */
    Event<ClientCommandRegistrationCallback> EVENT = EventFactory.createArrayBacked(ClientCommandRegistrationCallback.class,
            listeners -> (dispatcher, context) -> {
                for (var listener : listeners) listener.register(dispatcher, context);
            });

    /** Adds Brigadier commands; the source is the connection's suggestion provider. */
    void register(CommandDispatcher<ClientSuggestionProvider> dispatcher, CommandBuildContext buildContext);
}
