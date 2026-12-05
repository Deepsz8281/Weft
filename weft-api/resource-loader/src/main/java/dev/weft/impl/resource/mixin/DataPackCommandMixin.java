package dev.weft.impl.resource.mixin;

import dev.weft.impl.resource.ModPacks;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.DataPackCommand;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.server.commands.DataPackCommand
@Mixin(value = DataPackCommand.class, remap = false)
abstract class DataPackCommandMixin {
    @Inject(method = "disablePack(Lnet/minecraft/commands/CommandSourceStack;Lnet/minecraft/server/packs/repository/Pack;)I",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void weft$denyDisable(CommandSourceStack source, Pack pack, CallbackInfoReturnable<Integer> callback) {
        if (ModPacks.required(pack)) {
            source.sendFailure(Component.literal("Required Weft mod pack cannot be disabled: " + pack.getId()));
            callback.setReturnValue(0);
        }
    }
}
