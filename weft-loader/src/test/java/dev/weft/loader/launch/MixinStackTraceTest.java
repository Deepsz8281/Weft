package dev.weft.loader.launch;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MixinStackTraceTest {
    @Test
    void collectsFramesFromCausesAndSuppressedOnce() {
        var cause = exception("CauseError", "game.World");
        var suppressed = exception("Suppressed", "game.Render");
        var crash = exception("Crash", "game.Tick", "game.World");
        crash.initCause(cause);
        crash.addSuppressed(suppressed);
        cause.addSuppressed(crash); // A cycle must not loop forever.
        assertEquals(List.of("game.Tick", "game.World", "game.Render"), List.copyOf(MixinStackTrace.classesIn(crash)));
    }

    @Test
    void listsOnlyClassesWithMixins() {
        var crash = exception("Crash", "game.Tick", "game.World");
        var applied = Map.of("game.World", List.of("example.WorldMixin (example.mixins.json, mod: example)"));
        assertEquals("\n\t\tgame.World:\n\t\t\texample.WorldMixin (example.mixins.json, mod: example)",
                MixinStackTrace.describe(crash, name -> applied.getOrDefault(name, List.of())));
        assertEquals("None found", MixinStackTrace.describe(crash, name -> List.of()));
    }

    @Test
    void neverThrowsWithoutAMixinEnvironment() {
        assertDoesNotThrow(() -> MixinStackTrace.describe(new IllegalStateException("crash")));
        assertDoesNotThrow(() -> MixinStackTrace.describe(null));
    }

    private static Exception exception(String message, String... classes) {
        var exception = new Exception(message);
        var frames = new StackTraceElement[classes.length];
        for (int i = 0; i < classes.length; i++) {
            frames[i] = new StackTraceElement(classes[i], "method", "Source.java", i + 1);
        }
        exception.setStackTrace(frames);
        return exception;
    }
}
