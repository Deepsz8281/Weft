package dev.weft.impl.resource;

import dev.weft.api.resource.ResourceManagerHelper.Listener;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.*;

class ReloadListenersTest {
    private static final PackType DATA = PackType.SERVER_DATA;
    private final ReloadListeners registry = new ReloadListeners();

    @Test
    void ordersDependenciesAfterVanillaAndSeparatesPackTypes() {
        var first = new Probe(id("first"), List.of());
        var dependencies = new ArrayList<>(List.of(first.id()));
        var second = new Probe(id("second"), dependencies);
        var client = new Probe(first.id(), List.of());
        PreparableReloadListener vanilla = (state, prepare, barrier, apply) -> barrier.wait(null);

        registry.add(DATA, second);
        registry.add(DATA, first);
        registry.add(PackType.CLIENT_RESOURCES, client);
        dependencies.clear(); // Registration snapshots the declared dependencies.

        assertEquals(List.of(vanilla, first, second), registry.forReload(DATA, List.of(vanilla)));
        assertSame(client, registry.forReload(PackType.CLIENT_RESOURCES, List.of()).getFirst());
        assertThrows(IllegalArgumentException.class, () -> registry.add(DATA, first));
    }

    @Test
    void rejectsMissingDependenciesAndCyclesWithIds() {
        var first = id("first");
        var second = id("second");
        registry.add(DATA, new Probe(first, List.of(second)));
        var missing = assertThrows(IllegalStateException.class, () -> registry.forReload(DATA, List.of()));
        assertTrue(missing.getMessage().contains("probe:first requires missing entry probe:second"));

        registry.add(DATA, new Probe(second, List.of(first)));
        var cycle = assertThrows(IllegalStateException.class, () -> registry.forReload(DATA, List.of()));
        assertTrue(cycle.getMessage().contains("cycle"));
        assertTrue(cycle.getMessage().contains("probe:first"));
        assertTrue(cycle.getMessage().contains("probe:second"));
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath("probe", path); }

    private record Probe(Identifier id, List<Identifier> dependencies) implements Listener {
        @Override public CompletableFuture<Void> reload(SharedState state, Executor prepare, PreparationBarrier barrier, Executor apply) {
            return barrier.wait(null);
        }
    }
}
