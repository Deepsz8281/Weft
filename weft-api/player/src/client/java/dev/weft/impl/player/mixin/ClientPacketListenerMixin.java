package dev.weft.impl.player.mixin;

import dev.weft.api.player.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// VERIFY: javap -classpath "$client" -p -c -s net.minecraft.client.multiplayer.ClientPacketListener
@Mixin(value = ClientPacketListener.class, remap = false)
abstract class ClientPacketListenerMixin {
    @Unique private boolean weft$joined;

    @Inject(method = "handleLogin(Lnet/minecraft/network/protocol/game/ClientboundLoginPacket;)V", at = @At("RETURN"), require = 1)
    private void weft$join(ClientboundLoginPacket packet, CallbackInfo callback) {
        weft$joined = true;
        ClientPlayConnectionEvents.JOIN.invoker().onJoin((ClientPacketListener) (Object) this, Minecraft.getInstance());
    }

    @Inject(method = "close()V", at = @At("HEAD"), require = 1)
    private void weft$disconnect(CallbackInfo callback) {
        if (weft$joined) {
            weft$joined = false;
            ClientPlayConnectionEvents.DISCONNECT.invoker().onDisconnect((ClientPacketListener) (Object) this, Minecraft.getInstance());
        }
    }
}
