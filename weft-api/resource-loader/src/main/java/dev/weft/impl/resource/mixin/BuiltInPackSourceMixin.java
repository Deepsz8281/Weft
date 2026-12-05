package dev.weft.impl.resource.mixin;

import dev.weft.impl.resource.ModPacks;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.server.packs.repository.BuiltInPackSource
@Mixin(value = BuiltInPackSource.class, remap = false)
abstract class BuiltInPackSourceMixin {
    @Shadow @Final private PackType packType;

    @Inject(method = "loadPacks(Ljava/util/function/Consumer;)V", at = @At("RETURN"), require = 1)
    private void weft$appendModPacks(Consumer<Pack> output, CallbackInfo callback) { ModPacks.addPacks(packType, output); }
}
