package dev.weft.impl.registry.mixin;

import dev.weft.impl.registry.RegistryState;
import net.minecraft.core.MappedRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.core.MappedRegistry
@Mixin(value = MappedRegistry.class, remap = false)
abstract class MappedRegistryMixin implements RegistryState {
    @Shadow private boolean frozen;

    @Override public boolean weft$isFrozen() { return frozen; }
}
