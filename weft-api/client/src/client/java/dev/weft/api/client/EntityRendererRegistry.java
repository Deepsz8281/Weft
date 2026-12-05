package dev.weft.api.client;

import dev.weft.impl.client.mixin.EntityRenderersAccess;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/** Registers renderers for modded entity types. Call from {@code ClientModInitializer.onInitializeClient()}. */
public final class EntityRendererRegistry {
    private EntityRendererRegistry() {}

    /** Uses this provider whenever the client (re)creates entity renderers, for example on resource reload. */
    public static <T extends Entity> void register(EntityType<? extends T> type, EntityRendererProvider<T> provider) {
        EntityRenderersAccess.weft$providers().put(type, provider);
    }
}
