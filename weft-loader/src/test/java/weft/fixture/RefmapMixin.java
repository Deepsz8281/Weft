package weft.fixture;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// VERIFY: javap -classpath "$client" -p -c -s net.minecraft.client.gui.screens.TitleScreen; added()V.
// Deliberately use an alias here so the test fails if the refmap was not used.
@Mixin(targets = "net.minecraft.client.gui.screens.TitleScreen")
public abstract class RefmapMixin {
    @Inject(method = "fixtureAlias()V", at = @At("HEAD"), require = 1)
    private void fixture$ownRefmap(CallbackInfo callback) {
        System.out.println("fixture: mapped target reached");
    }
}
