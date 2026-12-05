package dev.weft.impl.player.mixin;

import dev.weft.api.player.ServerPlayerEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.server.level.ServerPlayer
@Mixin(value = ServerPlayer.class, remap = false)
abstract class ServerPlayerMixin {
    @Inject(method = "die(Lnet/minecraft/world/damagesource/DamageSource;)V", at = @At("RETURN"), require = 1)
    private void weft$afterDeath(DamageSource source, CallbackInfo callback) {
        ServerPlayerEvents.AFTER_DEATH.invoker().afterDeath((ServerPlayer) (Object) this, source);
    }
}
