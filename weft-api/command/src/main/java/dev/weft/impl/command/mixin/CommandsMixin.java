package dev.weft.impl.command.mixin;

import com.mojang.brigadier.CommandDispatcher;
import dev.weft.api.command.CommandRegistrationCallback;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// VERIFY: javap -classpath "$server" -p -c -s net.minecraft.commands.Commands
@Mixin(value = Commands.class, remap = false)
abstract class CommandsMixin {
    @Shadow public abstract CommandDispatcher<CommandSourceStack> getDispatcher();

    @Inject(method = "<init>(Lnet/minecraft/commands/Commands$CommandSelection;Lnet/minecraft/commands/CommandBuildContext;)V",
            at = @At("RETURN"), require = 1)
    private void weft$register(Commands.CommandSelection selection, CommandBuildContext context, CallbackInfo callback) {
        CommandRegistrationCallback.EVENT.invoker().register(getDispatcher(), context, selection);
    }
}
