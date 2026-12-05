package dev.weft.impl.networking.mixin;

import dev.weft.api.networking.DispatchThread;
import dev.weft.impl.networking.ClientReceivers;
import dev.weft.impl.networking.Negotiation;
import dev.weft.impl.networking.RegistryCheck;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.ClientConfigurationPacketListenerImpl;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// VERIFY: javap -classpath "$client" -p -c -s net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl
@Mixin(value = ClientCommonPacketListenerImpl.class, remap = false)
abstract class ClientCommonPacketListenerMixin {
    @Shadow @Final protected Minecraft minecraft;
    @Shadow @Final protected Connection connection;

    @Inject(method = "handleCustomPayload(Lnet/minecraft/network/protocol/common/ClientboundCustomPayloadPacket;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void weft$dispatch(ClientboundCustomPayloadPacket packet, CallbackInfo callback) {
        var payload = packet.payload();
        if (payload instanceof Negotiation.Advertisement advertisement) {
            callback.cancel();
            if ((Object) this instanceof ClientConfigurationPacketListenerImpl && Negotiation.state(connection).receive(advertisement)) {
                connection.send(new ServerboundCustomPayloadPacket(new Negotiation.Advertisement(ClientReceivers.S2C.ids())));
                // Only Weft servers send the advertisement, so a vanilla server never sees this payload.
                connection.send(new ServerboundCustomPayloadPacket(RegistryCheck.local()));
            }
        } else if ((Object) this instanceof ClientPacketListener listener && !(payload instanceof DiscardedPayload)
                && ClientReceivers.S2C.claims(payload)) {
            callback.cancel();
            var handler = ClientReceivers.S2C.get(payload);
            if (handler == null || connection.getPacketListener() != listener) return;
            if (handler.thread() == DispatchThread.MAIN) PacketUtils.ensureRunningOnSameThread(packet, listener, minecraft.packetProcessor());
            handler.receiver().receive(payload, minecraft, listener);
        }
    }
}
