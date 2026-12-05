package dev.weft.impl.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.weft.api.command.ClientCommandRegistrationCallback;
import dev.weft.api.command.ClientCommands;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;

public final class ClientCommandsImpl {
    private static volatile CommandDispatcher<ClientSuggestionProvider> dispatcher;

    private ClientCommandsImpl() {}

    /** Builds the client dispatcher and grafts its nodes into Vanilla's tree for suggestions and validation. */
    public static void rebuild(CommandDispatcher<ClientSuggestionProvider> vanilla, CommandBuildContext context) {
        var local = new CommandDispatcher<ClientSuggestionProvider>();
        ClientCommandRegistrationCallback.EVENT.invoker().register(local, context);
        dispatcher = local;
        for (var node : local.getRoot().getChildren()) {
            vanilla.getRoot().addChild(node);
        }
    }

    /** Runs the command locally when its first word is a client command; returns whether it was handled. */
    public static boolean execute(String command, ClientSuggestionProvider source) {
        var local = dispatcher;
        if (local == null) {
            return false;
        }
        int space = command.indexOf(' ');
        String name = space < 0 ? command : command.substring(0, space);
        if (local.getRoot().getChild(name) == null) {
            return false;
        }
        try {
            local.execute(command, source);
        } catch (CommandSyntaxException e) {
            ClientCommands.sendError(ComponentUtils.fromMessage(e.getRawMessage()));
        } catch (RuntimeException e) {
            ClientCommands.sendError(Component.literal("Client command failed: " + e));
        }
        return true;
    }
}
