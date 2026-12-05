package dev.weft.impl.interaction.mixin;

import dev.weft.api.interaction.AttackBlockCallback;
import dev.weft.api.interaction.AttackEntityCallback;
import dev.weft.api.interaction.UseBlockCallback;
import dev.weft.api.interaction.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.multiplayer.prediction.PredictiveAction;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// VERIFY: javap -classpath "$client" -p -c -s net.minecraft.client.multiplayer.MultiPlayerGameMode
@Mixin(value = MultiPlayerGameMode.class, remap = false)
abstract class MultiPlayerGameModeMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private ClientPacketListener connection;
    @Shadow private GameType localPlayerMode;
    @Shadow private boolean isDestroying;
    @Shadow private int destroyDelay;
    @Shadow public abstract void stopDestroyBlock();
    @Shadow private boolean sameDestroyTarget(BlockPos pos) { throw new AssertionError(); }
    @Shadow private void startPrediction(ClientLevel level, PredictiveAction action) { throw new AssertionError(); }

    @Inject(method = "useItemOn(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;startPrediction(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/client/multiplayer/prediction/PredictiveAction;)V"),
            cancellable = true, require = 1)
    private void weft$useBlock(LocalPlayer player, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> callback) {
        var level = minecraft.level;
        if (localPlayerMode == GameType.SPECTATOR || !level.getBlockState(hit.getBlockPos()).getBlock().isEnabled(level.enabledFeatures())) return;
        var result = UseBlockCallback.EVENT.invoker().use(player, level, hand, hit);
        if (result instanceof InteractionResult.Pass) return;
        if (result.consumesAction()) startPrediction(level, seq -> new ServerboundUseItemOnPacket(hand, hit, seq));
        callback.setReturnValue(result);
    }

    @Inject(method = "useItem(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;startPrediction(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/client/multiplayer/prediction/PredictiveAction;)V"),
            cancellable = true, require = 1)
    private void weft$useItem(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> callback) {
        if (player.getCooldowns().isOnCooldown(player.getItemInHand(hand))) return;
        var result = UseItemCallback.EVENT.invoker().use(player, minecraft.level, hand);
        if (result instanceof InteractionResult.Pass) return;
        if (result.consumesAction()) {
            if (result instanceof InteractionResult.Success success && success.heldItemTransformedTo() != null) {
                player.setItemInHand(hand, success.heldItemTransformedTo());
            }
            startPrediction(minecraft.level, seq -> new ServerboundUseItemPacket(hand, seq, player.getYRot(), player.getXRot()));
        }
        callback.setReturnValue(result);
    }

    @Inject(method = "startDestroyBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getAbilities()Lnet/minecraft/world/entity/player/Abilities;"),
            cancellable = true, require = 1)
    private void weft$attackBlock(BlockPos pos, Direction face, CallbackInfoReturnable<Boolean> callback) {
        var player = minecraft.player;
        var level = minecraft.level;
        boolean creative = player.getAbilities().instabuild;
        if (player.isSpectator() || (!creative && isDestroying && sameDestroyTarget(pos)) || level.getBlockState(pos).isAir()) return;
        var result = AttackBlockCallback.EVENT.invoker().attack(player, level, pos, face);
        if (result instanceof InteractionResult.Pass) return;
        if (result.consumesAction()) {
            stopDestroyBlock();
            startPrediction(level, seq -> new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, pos, face, seq));
            if (creative) destroyDelay = 5;
        }
        callback.setReturnValue(result.consumesAction());
    }

    @Inject(method = "attack(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"),
            cancellable = true, require = 1)
    private void weft$attackEntity(Player player, Entity target, CallbackInfo callback) {
        var result = AttackEntityCallback.EVENT.invoker().attack(player, player.level(), target);
        if (result instanceof InteractionResult.Pass) return;
        if (result.consumesAction()) {
            connection.send(new ServerboundAttackPacket(target.getId()));
            player.resetAttackStrengthTicker();
        }
        callback.cancel();
    }
}
