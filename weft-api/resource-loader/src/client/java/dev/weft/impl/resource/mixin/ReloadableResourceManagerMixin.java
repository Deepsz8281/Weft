package dev.weft.impl.resource.mixin;

import dev.weft.impl.resource.ReloadListeners;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.List;

// VERIFY: javap -classpath "$client" -p -c -s net.minecraft.server.packs.resources.ReloadableResourceManager
@Mixin(value = ReloadableResourceManager.class, remap = false)
abstract class ReloadableResourceManagerMixin {
    @Shadow @Final private PackType type;

    @ModifyArg(method = "createReload(Ljava/util/concurrent/Executor;Ljava/util/concurrent/Executor;Ljava/util/concurrent/CompletableFuture;Ljava/util/List;)Lnet/minecraft/server/packs/resources/ReloadInstance;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/SimpleReloadInstance;create(Lnet/minecraft/server/packs/resources/ResourceManager;Ljava/util/List;Ljava/util/concurrent/Executor;Ljava/util/concurrent/Executor;Ljava/util/concurrent/CompletableFuture;Z)Lnet/minecraft/server/packs/resources/ReloadInstance;"),
            index = 1, require = 1)
    private List<PreparableReloadListener> weft$appendListeners(List<PreparableReloadListener> vanilla) {
        return ReloadListeners.append(type, vanilla);
    }
}
