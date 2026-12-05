package dev.weft.impl.networking.mixin;

import dev.weft.impl.networking.ConnectionAccess;
import dev.weft.impl.networking.Negotiation;
import dev.weft.impl.networking.RegistryCheck;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.server.network.ServerCommonPacketListenerImpl
@Mixin(value = ServerCommonPacketListenerImpl.class, remap = false)
abstract class ServerCommonPacketListenerMixin implements ConnectionAccess {
    @Shadow @Final protected Connection connection;

    @Override public Connection weft$connection() { return connection; }

    @Inject(method = "handleCustomPayload(Lnet/minecraft/network/protocol/common/ServerboundCustomPayloadPacket;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void weft$readClientChannels(ServerboundCustomPayloadPacket packet, CallbackInfo callback) {
        if (packet.payload() instanceof Negotiation.Advertisement advertisement) {
            if ((Object) this instanceof ServerConfigurationPacketListenerImpl) Negotiation.state(connection).receive(advertisement);
            callback.cancel();
        } else if (packet.payload() instanceof RegistryCheck.Fingerprint fingerprint) {
            if ((Object) this instanceof ServerConfigurationPacketListenerImpl) Negotiation.state(connection).receive(fingerprint);
            callback.cancel();
        }
    }
}
