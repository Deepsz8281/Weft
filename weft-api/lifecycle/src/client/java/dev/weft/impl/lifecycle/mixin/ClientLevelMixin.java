package dev.weft.impl.lifecycle.mixin;

import dev.weft.api.lifecycle.ClientTickEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// VERIFY: javap -classpath "$client" -p -c -s net.minecraft.client.multiplayer.ClientLevel
@Mixin(value = ClientLevel.class, remap = false)
abstract class ClientLevelMixin {
    @Inject(method = "tick(Ljava/util/function/BooleanSupplier;)V", at = @At("HEAD"), require = 1)
    private void weft$startTick(CallbackInfo callback) { ClientTickEvents.START_LEVEL_TICK.invoker().tick((ClientLevel) (Object) this); }

    @Inject(method = "tick(Ljava/util/function/BooleanSupplier;)V", at = @At("RETURN"), require = 1)
    private void weft$endTick(CallbackInfo callback) { ClientTickEvents.END_LEVEL_TICK.invoker().tick((ClientLevel) (Object) this); }
}
