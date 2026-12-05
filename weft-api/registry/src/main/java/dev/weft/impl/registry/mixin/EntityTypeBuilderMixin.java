package dev.weft.impl.registry.mixin;

import com.mojang.datafixers.DSL.TypeReference;
import com.mojang.datafixers.types.Type;
import dev.weft.impl.registry.RegistryBootstrap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// VERIFY: javap -classpath "$server" -p -c -s 'net.minecraft.world.entity.EntityType$Builder' net.minecraft.util.Util
@Mixin(value = EntityType.Builder.class, remap = false)
abstract class EntityTypeBuilderMixin {
    @Redirect(method = "build(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/world/entity/EntityType;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Util;fetchChoiceType(Lcom/mojang/datafixers/DSL$TypeReference;Ljava/lang/String;)Lcom/mojang/datafixers/types/Type;"), require = 1)
    private Type<?> weft$skipVanillaSchemaCheckForModEntity(TypeReference reference, String name, ResourceKey<EntityType<?>> key) {
        return RegistryBootstrap.isWeftEntity(key) ? null : Util.fetchChoiceType(reference, name);
    }
}
