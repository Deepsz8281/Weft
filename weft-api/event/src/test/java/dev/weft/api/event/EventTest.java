package dev.weft.api.event;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

final class EventTest {
    private static Event<Runnable> event() {
        return EventFactory.createArrayBacked(Runnable.class, listeners -> () -> {
            for (Runnable listener : listeners) listener.run();
        });
    }

    @Test void registrationOrderAndSnapshot() {
        List<Integer> calls = new ArrayList<>();
        var event = event();
        event.register(() -> calls.add(1));
        Runnable previous = event.invoker();
        event.register(() -> calls.add(2));
        previous.run();
        event.invoker().run();
        assertEquals(List.of(1, 1, 2), calls);
    }

    @Test void phasesAreStableAndCyclesDoNotChangeTheSnapshot() {
        var first = Identifier.fromNamespaceAndPath("test", "first");
        var last = Identifier.fromNamespaceAndPath("test", "last");
        List<Integer> calls = new ArrayList<>();
        var event = event();
        event.register(last, () -> calls.add(4));
        event.register(() -> calls.add(2));
        event.addPhaseOrdering(first, Event.DEFAULT_PHASE);
        event.addPhaseOrdering(Event.DEFAULT_PHASE, last);
        event.addPhaseOrdering(Event.DEFAULT_PHASE, last);
        assertThrows(IllegalArgumentException.class, () -> event.addPhaseOrdering(last, first));
        event.register(first, () -> calls.add(1));
        event.register(() -> calls.add(3));
        event.invoker().run();
        assertEquals(List.of(1, 2, 3, 4), calls);
    }

    @Test void factoryControlsEmptyAndShortCircuitResults() {
        Event<Decision> event = EventFactory.createArrayBacked(Decision.class, listeners -> () -> {
            for (Decision listener : listeners) {
                int result = listener.choose();
                if (result != 0) return result;
            }
            return 0;
        });
        assertEquals(0, event.invoker().choose());
        event.register(() -> 0);
        event.register(() -> 42);
        event.register(() -> fail("The first nonzero result wins"));
        assertEquals(42, event.invoker().choose());
    }

    @Test void prioritySortsWithinPhasesAndKeepsTiesInRegistrationOrder() {
        var event = event();
        var first = Identifier.fromNamespaceAndPath("test", "first");
        List<Integer> calls = new ArrayList<>();
        event.addPhaseOrdering(first, Event.DEFAULT_PHASE);
        event.listen(Integer.MAX_VALUE, () -> calls.add(2));
        event.listen(Integer.MAX_VALUE, () -> calls.add(3));
        event.register(() -> calls.add(4));
        event.listen(Integer.MIN_VALUE, () -> calls.add(5));
        event.listen(first, Integer.MIN_VALUE, () -> calls.add(1));
        event.invoker().run();
        assertEquals(List.of(1, 2, 3, 4, 5), calls);
    }

    @Test void closingDuringDispatchLeavesThatSnapshotAndOtherRegistrationsAlone() {
        var event = event();
        var count = new AtomicInteger();
        Runnable callback = count::incrementAndGet;
        var removed = event.listen(callback);
        var retained = event.listen(callback);
        event.listen(1, removed::close);
        var old = event.invoker();
        old.run();
        assertEquals(2, count.get());
        removed.close();
        event.invoker().run();
        assertEquals(3, count.get());
        retained.close();
        event.invoker().run();
        assertEquals(3, count.get());
        old.run();
        assertEquals(5, count.get());
    }

    @Test void concurrentRegistrationNeverDropsAListener() {
        var event = event();
        var calls = new AtomicInteger();
        try (var executor = Executors.newFixedThreadPool(4)) {
            for (int i = 0; i < 100; i++) executor.submit(() -> event.register(calls::incrementAndGet));
        }
        event.invoker().run();
        assertEquals(100, calls.get());
    }

    private interface Decision { int choose(); }
}
