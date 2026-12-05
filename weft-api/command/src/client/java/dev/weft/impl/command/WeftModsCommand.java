package dev.weft.impl.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.weft.api.ClientModInitializer;
import dev.weft.api.command.ClientCommandRegistrationCallback;
import dev.weft.api.command.ClientCommands;
import dev.weft.api.loader.ModInfo;
import dev.weft.api.loader.WeftLoader;
import net.minecraft.ChatFormatting;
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
                    List<ModInfo> mods = WeftLoader.getMods();
                    ClientCommands.sendFeedback(Component.literal(mods.size() + " active mod(s):").withStyle(ChatFormatting.GOLD));
                    for (ModInfo mod : mods) {
                        ClientCommands.sendFeedback(line(mod));
                    }
                    return mods.size();
                })));
    }

    static Component line(ModInfo mod) {
        var line = Component.literal(" " + mod.id()).withStyle(ChatFormatting.WHITE)
                .append(Component.literal(" " + mod.version()).withStyle(ChatFormatting.GRAY));
        if (!mod.name().equals(mod.id())) {
            line.append(Component.literal(" (" + mod.name() + ")").withStyle(ChatFormatting.DARK_GRAY));
        }
        mod.bundledBy().ifPresent(parent ->
                line.append(Component.literal(" – bundled by " + parent).withStyle(ChatFormatting.DARK_GRAY)));
        return line;
    }
}
