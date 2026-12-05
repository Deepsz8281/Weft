package dev.weft.impl.command.mixin;

import com.mojang.brigadier.CommandDispatcher;
import dev.weft.impl.command.ClientCommandsImpl;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.world.flag.FeatureFlagSet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// VERIFY: javap -classpath "$client" -p -c -s net.minecraft.client.multiplayer.ClientPacketListener
@Mixin(value = ClientPacketListener.class, remap = false)
abstract class ClientPacketListenerMixin {
    @Shadow private CommandDispatcher<ClientSuggestionProvider> commands;
    @Shadow @Final private ClientSuggestionProvider suggestionsProvider;
    @Shadow @Final private RegistryAccess.Frozen registryAccess;
    @Shadow @Final private FeatureFlagSet enabledFeatures;

    @Inject(method = "handleCommands(Lnet/minecraft/network/protocol/game/ClientboundCommandsPacket;)V", at = @At("RETURN"), require = 1)
    private void weft$addClientCommands(ClientboundCommandsPacket packet, CallbackInfo callback) {
        ClientCommandsImpl.rebuild(commands, CommandBuildContext.simple(registryAccess, enabledFeatures));
    }

    @Inject(method = "sendCommand(Ljava/lang/String;)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void weft$runClientCommand(String command, CallbackInfo callback) {
        if (ClientCommandsImpl.execute(command, suggestionsProvider)) {
            callback.cancel();
        }
    }

    @Inject(method = "sendUnattendedCommand(Ljava/lang/String;Lnet/minecraft/client/gui/screens/Screen;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void weft$runUnattendedClientCommand(String command, Screen screenAfterCommand, CallbackInfo callback) {
        if (ClientCommandsImpl.execute(command, suggestionsProvider)) {
            Minecraft.getInstance().setScreen(screenAfterCommand);
            callback.cancel();
        }
    }
}
