package dev.weft.api.command;

import com.mojang.brigadier.CommandDispatcher;
import dev.weft.api.event.Event;
import dev.weft.api.event.EventFactory;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/** Server command registration, including for the integrated single-player server. */
@FunctionalInterface
public interface CommandRegistrationCallback {
    /** Fires after vanilla has registered commands, whenever the server builds a dispatcher (including reloads). */
    Event<CommandRegistrationCallback> EVENT = EventFactory.createArrayBacked(CommandRegistrationCallback.class,
            listeners -> (dispatcher, context, selection) -> {
                for (var listener : listeners) listener.register(dispatcher, context, selection);
            });

    /** Adds Brigadier commands to this dispatcher using the supplied registry-aware command build context. */
    void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext buildContext, Commands.CommandSelection selection);
}
