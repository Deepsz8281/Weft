package dev.weft.impl.resource.mixin;

import dev.weft.impl.resource.ModPacks;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.server.packs.repository.PackRepository
@Mixin(value = PackRepository.class, remap = false)
abstract class RequiredPacksMixin {
    @Shadow public abstract Pack getPack(String id);

    @Inject(method = "removePack(Ljava/lang/String;)Z", at = @At("HEAD"), cancellable = true, require = 1)
    private void weft$preventRemoval(String id, CallbackInfoReturnable<Boolean> callback) {
        if (ModPacks.required(getPack(id))) callback.setReturnValue(false);
    }
}
