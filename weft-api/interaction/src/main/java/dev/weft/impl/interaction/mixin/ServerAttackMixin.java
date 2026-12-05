package dev.weft.impl.interaction.mixin;

import dev.weft.api.interaction.AttackEntityCallback;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.server.network.ServerGamePacketListenerImpl
@Mixin(value = ServerGamePacketListenerImpl.class, remap = false)
abstract class ServerAttackMixin {
    @Redirect(method = "handleAttack(Lnet/minecraft/network/protocol/game/ServerboundAttackPacket;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;attack(Lnet/minecraft/world/entity/Entity;)V"), require = 1)
    private void weft$attackEntity(ServerPlayer player, Entity target) {
        if (AttackEntityCallback.EVENT.invoker().attack(player, player.level(), target) instanceof InteractionResult.Pass) {
            player.attack(target);
        }
    }
}
