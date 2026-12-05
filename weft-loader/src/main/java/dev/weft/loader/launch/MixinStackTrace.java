package dev.weft.loader.launch;

import org.spongepowered.asm.mixin.FabricUtil;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.transformer.ClassInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Names the Mixins applied to the classes in a crash's stack trace, with the mod that owns each one, so
 * players can see which mods changed the code that crashed.
 */
public final class MixinStackTrace {
    private MixinStackTrace() {}

    /** The crash report detail for this throwable. Never throws. */
    public static String describe(Throwable crash) {
        try {
            return describe(crash, MixinStackTrace::appliedMixins);
        } catch (RuntimeException | LinkageError e) {
            return "unavailable: " + e;
        }
    }

    static String describe(Throwable crash, Function<String, List<String>> mixinsOf) {
        var out = new StringBuilder();
        for (String className : classesIn(crash)) {
            List<String> mixins = mixinsOf.apply(className);
            if (mixins.isEmpty()) {
                continue;
            }
            out.append("\n\t\t").append(className).append(':');
            for (String mixin : mixins) {
                out.append("\n\t\t\t").append(mixin);
            }
        }
        return out.isEmpty() ? "None found" : out.toString();
    }

    /** Classes of every frame in the throwable, its causes and suppressed throwables, in first-seen order. */
    static Set<String> classesIn(Throwable crash) {
        var classes = new LinkedHashSet<String>();
        var seen = Collections.newSetFromMap(new IdentityHashMap<Throwable, Boolean>());
        var pending = new ArrayList<Throwable>();
        if (crash != null) pending.add(crash);
        while (!pending.isEmpty()) {
            Throwable next = pending.removeLast();
            if (!seen.add(next)) {
                continue;
            }
            for (StackTraceElement frame : next.getStackTrace()) {
                classes.add(frame.getClassName());
            }
            if (next.getCause() != null) pending.add(next.getCause());
            Collections.addAll(pending, next.getSuppressed());
        }
        return classes;
    }

    private static List<String> appliedMixins(String className) {
        ClassInfo info = ClassInfo.fromCache(className.replace('.', '/'));
        if (info == null) {
            return List.of();
        }
        var mixins = new ArrayList<String>();
        for (IMixinInfo mixin : info.getAppliedMixins()) {
            var config = mixin.getConfig();
            mixins.add(mixin.getClassName() + " (" + config.getName() + ", mod: " + FabricUtil.getModId(config, "unknown") + ")");
        }
        Collections.sort(mixins);
        return mixins;
    }
}
