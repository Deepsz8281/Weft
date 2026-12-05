package dev.weft.impl.client.mixin;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

// VERIFY: javap -classpath "$client" -p -s net.minecraft.client.renderer.entity.EntityRenderers
@Mixin(value = EntityRenderers.class, remap = false)
public interface EntityRenderersAccess {
    @Accessor("PROVIDERS")
    static Map<EntityType<?>, EntityRendererProvider<?>> weft$providers() {
        throw new AssertionError("Mixin did not apply");
    }
}
