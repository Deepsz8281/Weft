package dev.weft.impl.resource.mixin;

import dev.weft.impl.resource.ModPacks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Collection;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.server.MinecraftServer
@Mixin(value = MinecraftServer.class, remap = false)
abstract class ServerPacksMixin {
    @Shadow public abstract PackRepository getPackRepository();

    // Vanilla opens the caller's list before it updates the repository's selection.
    @ModifyVariable(method = "reloadResources(Ljava/util/Collection;)Ljava/util/concurrent/CompletableFuture;",
            at = @At("HEAD"), argsOnly = true, require = 1)
    private Collection<String> weft$keepRequiredPacks(Collection<String> requested) {
        return ModPacks.includeRequired(getPackRepository(), requested);
    }
}
