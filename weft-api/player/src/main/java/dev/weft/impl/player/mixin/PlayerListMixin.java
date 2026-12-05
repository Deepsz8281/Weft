package dev.weft.impl.player.mixin;

import dev.weft.api.player.ServerPlayConnectionEvents;
import dev.weft.api.player.ServerPlayerEvents;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.server.players.PlayerList
@Mixin(value = PlayerList.class, remap = false)
abstract class PlayerListMixin {
    @Shadow @Final private MinecraftServer server;

    @Inject(method = "placeNewPlayer(Lnet/minecraft/network/Connection;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/network/CommonListenerCookie;)V",
            at = @At("RETURN"), require = 1)
    private void weft$join(Connection connection, ServerPlayer player, CommonListenerCookie cookie, CallbackInfo callback) {
        ServerPlayConnectionEvents.JOIN.invoker().onJoin(player, server);
    }

    @Inject(method = "remove(Lnet/minecraft/server/level/ServerPlayer;)V", at = @At("HEAD"), require = 1)
    private void weft$disconnect(ServerPlayer player, CallbackInfo callback) {
        ServerPlayConnectionEvents.DISCONNECT.invoker().onDisconnect(player, server);
    }

    @Inject(method = "respawn(Lnet/minecraft/server/level/ServerPlayer;ZLnet/minecraft/world/entity/Entity$RemovalReason;)Lnet/minecraft/server/level/ServerPlayer;",
            at = @At("RETURN"), require = 1)
    private void weft$respawn(ServerPlayer oldPlayer, boolean keepAllPlayerData, Entity.RemovalReason reason,
                              CallbackInfoReturnable<ServerPlayer> callback) {
        ServerPlayerEvents.AFTER_RESPAWN.invoker().afterRespawn(oldPlayer, callback.getReturnValue(), keepAllPlayerData);
    }
}
