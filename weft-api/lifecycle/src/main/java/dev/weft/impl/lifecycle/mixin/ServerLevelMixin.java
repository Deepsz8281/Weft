package dev.weft.impl.lifecycle.mixin;

import dev.weft.api.lifecycle.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.server.level.ServerLevel
@Mixin(value = ServerLevel.class, remap = false)
abstract class ServerLevelMixin {
    @Inject(method = "tick(Ljava/util/function/BooleanSupplier;)V", at = @At("HEAD"), require = 1)
    private void weft$startTick(CallbackInfo callback) { ServerTickEvents.START_LEVEL_TICK.invoker().tick((ServerLevel) (Object) this); }

    @Inject(method = "tick(Ljava/util/function/BooleanSupplier;)V", at = @At("RETURN"), require = 1)
    private void weft$endTick(CallbackInfo callback) { ServerTickEvents.END_LEVEL_TICK.invoker().tick((ServerLevel) (Object) this); }
}
