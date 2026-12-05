package dev.weft.impl.lifecycle.mixin;

import dev.weft.api.lifecycle.ClientLifecycleEvents;
import dev.weft.api.lifecycle.ClientTickEvents;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// VERIFY: javap -classpath "$client" -p -c -s net.minecraft.client.Minecraft
@Mixin(value = Minecraft.class, remap = false)
abstract class MinecraftMixin {
    @Inject(method = "onGameLoadFinished(Lnet/minecraft/client/Minecraft$GameLoadCookie;)V", at = @At("RETURN"), require = 1)
    private void weft$started(CallbackInfo callback) { ClientLifecycleEvents.CLIENT_STARTED.invoker().onClient((Minecraft) (Object) this); }

    @Inject(method = "close()V", at = @At("HEAD"), require = 1)
    private void weft$stopping(CallbackInfo callback) { ClientLifecycleEvents.CLIENT_STOPPING.invoker().onClient((Minecraft) (Object) this); }

    @Inject(method = "tick()V", at = @At("HEAD"), require = 1)
    private void weft$startTick(CallbackInfo callback) { ClientTickEvents.START_CLIENT_TICK.invoker().tick((Minecraft) (Object) this); }

    @Inject(method = "tick()V", at = @At("RETURN"), require = 1)
    private void weft$endTick(CallbackInfo callback) { ClientTickEvents.END_CLIENT_TICK.invoker().tick((Minecraft) (Object) this); }
}
