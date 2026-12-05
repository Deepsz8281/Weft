package dev.weft.loader.mixin;

import dev.weft.loader.launch.Entrypoints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.invoke.MethodHandles;
import java.util.function.Supplier;

/** Adds the active Weft mods to every crash report and system report. */
@Mixin(targets = LifecycleTargets.SYSTEM_REPORT, remap = false)
abstract class SystemReportMixin {
    @Shadow
    public abstract void setDetail(String key, Supplier<String> valueSupplier);

    @Inject(method = "<init>()V", at = @At("RETURN"), require = 1)
    private void weft$addMods(CallbackInfo callback) {
        Class<?> anchor = MethodHandles.lookup().lookupClass();
        setDetail("Weft Mods", () -> Entrypoints.describeMods(anchor));
        setDetail("Weft Log", () -> {
            var log = dev.weft.loader.WeftLog.filePath();
            return log == null ? "not written" : log.toString();
        });
    }
}
