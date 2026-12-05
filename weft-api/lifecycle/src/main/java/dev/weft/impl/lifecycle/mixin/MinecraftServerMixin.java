package dev.weft.impl.lifecycle.mixin;

import dev.weft.api.lifecycle.ServerLifecycleEvents;
import dev.weft.api.lifecycle.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.server.MinecraftServer
@Mixin(value = MinecraftServer.class, remap = false)
abstract class MinecraftServerMixin {
    @Unique private boolean weft$stopping;
    @Unique private boolean weft$stopped;

    @Inject(method = "runServer()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;initServer()Z"), require = 1)
    private void weft$starting(CallbackInfo callback) { ServerLifecycleEvents.STARTING.invoker().onServer((MinecraftServer) (Object) this); }

    @Inject(method = "runServer()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;loadStatusIcon()Ljava/util/Optional;"), require = 1)
    private void weft$started(CallbackInfo callback) { ServerLifecycleEvents.STARTED.invoker().onServer((MinecraftServer) (Object) this); }

    @Inject(method = "stopServer()V", at = @At("HEAD"), require = 1)
    private void weft$stopping(CallbackInfo callback) {
        if (!weft$stopping) {
            weft$stopping = true;
            ServerLifecycleEvents.STOPPING.invoker().onServer((MinecraftServer) (Object) this);
        }
    }

    @Inject(method = "stopServer()V", at = @At("RETURN"), require = 1)
    private void weft$stopped(CallbackInfo callback) {
        if (!weft$stopped) {
            weft$stopped = true;
            ServerLifecycleEvents.STOPPED.invoker().onServer((MinecraftServer) (Object) this);
        }
    }

    @Inject(method = "tickServer(Ljava/util/function/BooleanSupplier;)V", at = @At("HEAD"), require = 1)
    private void weft$startTick(CallbackInfo callback) { ServerTickEvents.START_SERVER_TICK.invoker().tick((MinecraftServer) (Object) this); }

    @Inject(method = "tickServer(Ljava/util/function/BooleanSupplier;)V", at = @At("RETURN"), require = 1)
    private void weft$endTick(CallbackInfo callback) { ServerTickEvents.END_SERVER_TICK.invoker().tick((MinecraftServer) (Object) this); }
}
