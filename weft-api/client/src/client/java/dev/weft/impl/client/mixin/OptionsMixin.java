package dev.weft.impl.client.mixin;

import dev.weft.impl.client.KeyMappings;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// VERIFY: javap -classpath "$client" -p -c -s net.minecraft.client.Options
@Mixin(value = Options.class, remap = false)
abstract class OptionsMixin {
    @Shadow @Final @Mutable public KeyMapping[] keyMappings;
    @Unique private boolean weft$addedMappings;

    // Options calls load at the end of construction, after building the vanilla key array.
    @Inject(method = "load()V", at = @At("HEAD"), require = 1)
    private void weft$addKeyMappings(CallbackInfo callback) {
        if (!weft$addedMappings) {
            keyMappings = KeyMappings.append(keyMappings);
            weft$addedMappings = true;
        }
    }
}
