package dev.weft.loader.mixin;

import dev.weft.loader.launch.Entrypoints;
import dev.weft.loader.launch.MixinStackTrace;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.invoke.MethodHandles;
import java.util.function.Supplier;

/** Adds "Mixins in Stacktrace" to every crash report: the Mixins, and their mods, in the crashing classes. */
@Mixin(targets = LifecycleTargets.CRASH_REPORT, remap = false)
abstract class CrashReportMixin {
    @Inject(method = LifecycleTargets.CRASH_REPORT_INIT, at = @At("RETURN"), require = 1)
    private void weft$addMixinsInStacktrace(String title, Throwable exception, CallbackInfo callback) {
        try {
            // The loader compiles without Minecraft, so it reaches the report's SystemReport reflectively.
            Object report = getClass().getMethod("getSystemReport").invoke(this);
            var setDetail = report.getClass().getMethod("setDetail", String.class, Supplier.class);
            Class<?> anchor = MethodHandles.lookup().lookupClass();
            setDetail.invoke(report, "Suspected Mods", (Supplier<String>) () -> Entrypoints.suspectedMods(anchor, exception));
            setDetail.invoke(report, "Mixins in Stacktrace", (Supplier<String>) () -> MixinStackTrace.describe(exception));
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // A crash report must still be written without this detail.
        }
    }
}
