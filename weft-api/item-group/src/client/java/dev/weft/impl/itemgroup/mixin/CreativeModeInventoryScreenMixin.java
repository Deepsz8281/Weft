package dev.weft.impl.itemgroup.mixin;

import dev.weft.impl.itemgroup.CustomTabs;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

// VERIFY: javap -classpath "$client" -p -c -s net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen
@Mixin(value = CreativeModeInventoryScreen.class, remap = false)
abstract class CreativeModeInventoryScreenMixin extends Screen {
    @Shadow private static CreativeModeTab selectedTab;
    @Shadow private void selectTab(CreativeModeTab tab) { throw new AssertionError(); }
    @Unique private Button weft$pageButton;

    protected CreativeModeInventoryScreenMixin(Component title) { super(title); }

    @Inject(method = "init()V", at = @At("RETURN"), require = 1)
    private void weft$addPageButton(CallbackInfo callback) {
        if (minecraft.player == null || !minecraft.player.hasInfiniteMaterials()) return;
        weft$pageButton = addRenderableWidget(Button.builder(Component.empty(), button -> {
            var tabs = CreativeModeTabs.tabs();
            var pages = CustomTabs.visiblePages(tabs);
            int next = pages.get((pages.indexOf(CustomTabs.page(selectedTab)) + 1) % pages.size());
            selectTab(tabs.stream().filter(tab -> CustomTabs.page(tab) == next).findFirst().orElseThrow());
            weft$updatePageButton();
        }).bounds(width / 2 + 50, Math.max(0, (height - 136) / 2 - 51), 47, 18).build());
        weft$updatePageButton();
    }

    @Inject(method = "containerTick()V", at = @At("RETURN"), require = 1)
    private void weft$refreshPageButton(CallbackInfo callback) { weft$updatePageButton(); }

    @Unique
    private void weft$updatePageButton() {
        if (weft$pageButton == null) return;
        var pages = CustomTabs.visiblePages(CreativeModeTabs.tabs());
        weft$pageButton.visible = pages.size() > 1;
        weft$pageButton.setMessage(Component.literal((1 + pages.indexOf(CustomTabs.page(selectedTab))) + "/" + pages.size() + " >"));
    }

    // The fifth tabs() call is in getTooltipFromContainerItem. Leave it alone so tooltips can list every category.
    @Redirect(method = {
            "mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z",
            "mouseReleased(Lnet/minecraft/client/input/MouseButtonEvent;)Z",
            "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
            "extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"
    }, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/CreativeModeTabs;tabs()Ljava/util/List;"), require = 4, allow = 4)
    private List<CreativeModeTab> weft$activePage() {
        int page = CustomTabs.page(selectedTab);
        return CreativeModeTabs.tabs().stream().filter(tab -> CustomTabs.page(tab) == page).toList();
    }
}
