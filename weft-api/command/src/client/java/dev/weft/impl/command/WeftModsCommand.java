package dev.weft.impl.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.weft.api.ClientModInitializer;
import dev.weft.api.command.ClientCommandRegistrationCallback;
import dev.weft.api.command.ClientCommands;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Client command {@code /weft mods}: lists the mods active on this client in initialization order. */
public final class WeftModsCommand implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> register(dispatcher));
    }

    static void register(CommandDispatcher<ClientSuggestionProvider> dispatcher) {
        dispatcher.register(LiteralArgumentBuilder.<ClientSuggestionProvider>literal("weft")
                .then(LiteralArgumentBuilder.<ClientSuggestionProvider>literal("mods").executes(command -> {
                    List<Component> lines = WeftModsText.lines();
                    lines.forEach(ClientCommands::sendFeedback);
                    return lines.size() - 1;
                })));
    }
}
