package dev.weft.testmod;

import dev.weft.api.resource.ResourceManagerHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.Resource;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

public final class ReloadProbe {
    private static final String PACK = "weft:testmod";
    private ReloadProbe() {}

    public static void register(PackType type, Identifier... expectedResources) {
        var expected = List.of(expectedResources);
        var first = TestMod.id("probe/first");
        var second = TestMod.id("probe/second");
        var checked = new PreparableReloadListener.StateKey<Boolean>();
        // Register in reverse order to verify that dependency order, not registration order, wins.
        ResourceManagerHelper.registerReloadListener(type, new Listener(second, List.of(first), state -> {
            if (!state.get(checked)) throw new IllegalStateException("Missing reload result from " + first);
            TestMod.LOGGER.info("[Weft Test] {} reload order OK; {} only from {}", type, expected, PACK);
        }));
        ResourceManagerHelper.registerReloadListener(type, new Listener(first, List.of(), state -> {
            for (var id : expected) {
                var sources = state.resourceManager().getResourceStack(id).stream().map(Resource::sourcePackId).toList();
                if (!sources.equals(List.of(PACK))) {
                    throw new IllegalStateException("Expected one " + id + " from " + PACK + "; found " + sources);
                }
            }
            state.set(checked, true);
        }));
    }

    private record Listener(Identifier id, List<Identifier> dependencies, Consumer<SharedState> apply)
            implements ResourceManagerHelper.Listener {
        @Override public CompletableFuture<Void> reload(SharedState state, Executor prepare, PreparationBarrier barrier, Executor applyExecutor) {
            return barrier.wait(state).thenAcceptAsync(apply, applyExecutor);
        }
    }
}
