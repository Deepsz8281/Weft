package dev.weft.api.resource;

import dev.weft.impl.resource.ReloadListeners;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;

import java.util.Collection;
import java.util.List;

/** Adds identifiable reload listeners to the client resource or server data reload pipeline. */
public final class ResourceManagerHelper {
    private ResourceManagerHelper() {}

    /**
     * Registers a listener with a unique ID for this pack type. Register in the appropriate initializer,
     * before the first reload. Dependencies name listeners of the same pack type; their apply steps
     * complete first, but preparations may run in parallel with each other and with vanilla.
     * Weft listeners apply after vanilla's listeners. Unknown IDs and cycles fail the reload.
     */
    public static void registerReloadListener(PackType type, Listener listener) {
        ReloadListeners.register(type, listener);
    }

    /** A vanilla reload listener with a stable ID and optional apply-order dependencies. */
    public interface Listener extends PreparableReloadListener {
        /** Returns the unique identifier used to order and diagnose this listener. */
        Identifier id();

        /** Returns the IDs that must apply before this listener. The default is no dependencies. */
        default Collection<Identifier> dependencies() { return List.of(); }

        /** Returns the listener's ID for vanilla reload logs. */
        @Override default String getName() { return id().toString(); }
    }
}
