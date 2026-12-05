package dev.weft.api.client;

import dev.weft.impl.client.mixin.BlockEntityRenderersAccess;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Registers renderers for modded block entity types. Call from {@code ClientModInitializer.onInitializeClient()}. */
public final class BlockEntityRendererRegistry {
    private BlockEntityRendererRegistry() {}

    /** Uses this provider whenever the client (re)creates block entity renderers. */
    public static <T extends BlockEntity, S extends BlockEntityRenderState> void register(
            BlockEntityType<? extends T> type, BlockEntityRendererProvider<T, S> provider) {
        BlockEntityRenderersAccess.weft$providers().put(type, provider);
    }
}
