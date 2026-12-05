package dev.weft.impl.networking.mixin;

import dev.weft.api.networking.DispatchThread;
import dev.weft.impl.networking.ConnectionAccess;
import dev.weft.impl.networking.PlayChannels;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.server.network.ServerGamePacketListenerImpl
@Mixin(value = ServerGamePacketListenerImpl.class, remap = false)
abstract class ServerPlayPacketListenerMixin {
    @Inject(method = "handleCustomPayload(Lnet/minecraft/network/protocol/common/ServerboundCustomPayloadPacket;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void weft$dispatchPlay(ServerboundCustomPayloadPacket packet, CallbackInfo callback) {
        var receivers = PlayChannels.C2S.receivers;
        var payload = packet.payload();
        if (payload instanceof DiscardedPayload || !receivers.claims(payload)) return;
        callback.cancel();
        var handler = receivers.get(payload);
        if (handler == null) return;
        var listener = (ServerGamePacketListenerImpl) (Object) this;
        if (((ConnectionAccess) listener).weft$connection().getPacketListener() != listener) return;
        var player = listener.getPlayer();
        var server = player.level().getServer();
        if (handler.thread() == DispatchThread.MAIN) PacketUtils.ensureRunningOnSameThread(packet, listener, server.packetProcessor());
        handler.receiver().receive(payload, server, player);
    }
}
