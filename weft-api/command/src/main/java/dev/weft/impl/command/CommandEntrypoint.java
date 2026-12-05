package dev.weft.impl.command;

import dev.weft.api.ModInitializer;
import dev.weft.api.command.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class CommandEntrypoint implements ModInitializer {
    @Override
    public void onInitialize() {
        // Dedicated servers only: in single player the client command of the same name answers locally.
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> {
            if (selection != Commands.CommandSelection.DEDICATED) {
                return;
            }
            dispatcher.register(Commands.literal("weft")
                    .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .then(Commands.literal("mods").executes(command -> {
                        List<Component> lines = WeftModsText.lines();
                        lines.forEach(line -> command.getSource().sendSuccess(() -> line, false));
                        return lines.size() - 1;
                    })));
        });
    }
}
