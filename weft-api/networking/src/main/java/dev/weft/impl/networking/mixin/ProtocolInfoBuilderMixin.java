package dev.weft.impl.networking.mixin;

import dev.weft.impl.networking.PayloadCodecs;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketType;
import net.minecraft.network.protocol.ProtocolInfoBuilder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.network.protocol.ProtocolInfoBuilder net.minecraft.network.protocol.game.GameProtocols net.minecraft.network.protocol.configuration.ConfigurationProtocols
@Mixin(value = ProtocolInfoBuilder.class, remap = false)
abstract class ProtocolInfoBuilderMixin {
    @Shadow @Final private ConnectionProtocol protocol;

    @ModifyVariable(method = "addPacket(Lnet/minecraft/network/protocol/PacketType;Lnet/minecraft/network/codec/StreamCodec;)Lnet/minecraft/network/protocol/ProtocolInfoBuilder;",
            at = @At("HEAD"), argsOnly = true, require = 1)
    private StreamCodec<?, ?> weft$wrapPayloadCodec(StreamCodec<?, ?> vanilla, PacketType<?> type, StreamCodec<?, ?> original) {
        return PayloadCodecs.wrap(protocol, type, vanilla);
    }
}
