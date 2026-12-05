package dev.weft.impl.client.mixin;

import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

// VERIFY: javap -classpath "$client" -p -s net.minecraft.client.renderer.blockentity.BlockEntityRenderers
@Mixin(value = BlockEntityRenderers.class, remap = false)
public interface BlockEntityRenderersAccess {
    @Accessor("PROVIDERS")
    static Map<BlockEntityType<?>, BlockEntityRendererProvider<?, ?>> weft$providers() {
        throw new AssertionError("Mixin did not apply");
    }
}
