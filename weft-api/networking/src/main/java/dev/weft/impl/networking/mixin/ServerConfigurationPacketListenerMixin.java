package dev.weft.impl.networking.mixin;

import dev.weft.impl.networking.ConnectionAccess;
import dev.weft.impl.networking.Negotiation;
import dev.weft.impl.networking.PlayChannels;
import dev.weft.impl.networking.RegistryCheck;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.server.network.ServerConfigurationPacketListenerImpl
@Mixin(value = ServerConfigurationPacketListenerImpl.class, remap = false)
abstract class ServerConfigurationPacketListenerMixin {
    @Inject(method = "startConfiguration()V", at = @At("HEAD"), require = 1)
    private void weft$sendServerChannels(CallbackInfo callback) {
        var listener = (ServerConfigurationPacketListenerImpl) (Object) this;
        Negotiation.state(((ConnectionAccess) listener).weft$connection()).begin();
        listener.send(new ClientboundCustomPayloadPacket(new Negotiation.Advertisement(PlayChannels.C2S.receivers.ids())));
    }

    // Runs after vanilla moves this packet to the server thread and before it sends the registry data.
    @Inject(method = "handleSelectKnownPacks(Lnet/minecraft/network/protocol/configuration/ServerboundSelectKnownPacks;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/config/SynchronizeRegistriesTask;handleResponse(Ljava/util/List;Ljava/util/function/Consumer;)V"),
            cancellable = true, require = 1)
    private void weft$checkRequirements(CallbackInfo callback) {
        var listener = (ServerConfigurationPacketListenerImpl) (Object) this;
        var state = Negotiation.state(((ConnectionAccess) listener).weft$connection());
        state.finish();
        var reason = Negotiation.missingRequirement(state);
        var fingerprint = state.fingerprint();
        if (reason == null && fingerprint != null) reason = RegistryCheck.compare(RegistryCheck.local(), fingerprint);
        if (reason != null) {
            listener.disconnect(reason);
            callback.cancel();
        }
    }
}
