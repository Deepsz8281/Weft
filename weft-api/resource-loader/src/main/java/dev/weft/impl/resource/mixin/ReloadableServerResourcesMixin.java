package dev.weft.impl.resource.mixin;

import dev.weft.impl.resource.ReloadListeners;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.server.ReloadableServerResources
@Mixin(value = ReloadableServerResources.class, remap = false)
abstract class ReloadableServerResourcesMixin {
    @Inject(method = "listeners()Ljava/util/List;", at = @At("RETURN"), cancellable = true, require = 1)
    private void weft$appendListeners(CallbackInfoReturnable<List<PreparableReloadListener>> callback) {
        callback.setReturnValue(ReloadListeners.append(PackType.SERVER_DATA, callback.getReturnValue()));
    }
}
