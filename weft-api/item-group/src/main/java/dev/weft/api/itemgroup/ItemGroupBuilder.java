package dev.weft.api.itemgroup;

import dev.weft.impl.itemgroup.CustomTabs;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;
import java.util.function.Supplier;

/** Builds a registry-backed creative tab, automatically placed on a Weft page next to the vanilla page. */
public final class ItemGroupBuilder {
    private final String modId;
    private final String path;
    private Component title;
    private Supplier<ItemStack> icon;
    private ItemGroupEvents.ModifyEntries entries;

    private ItemGroupBuilder(String modId, String path) {
        this.modId = Objects.requireNonNull(modId);
        this.path = Objects.requireNonNull(path);
    }

    /** Starts building the tab named {@code modId:path}. Call {@link #register()} from common initialization. */
    public static ItemGroupBuilder create(String modId, String path) { return new ItemGroupBuilder(modId, path); }

    /** Sets the required display title, which can be translatable. */
    public ItemGroupBuilder title(Component title) { this.title = Objects.requireNonNull(title); return this; }

    /** Sets the required supplier for the tab's icon. */
    public ItemGroupBuilder icon(Supplier<ItemStack> icon) { this.icon = Objects.requireNonNull(icon); return this; }

    /** Sets the required generator for entries. It is evaluated on the client when creative contents are built. */
    public ItemGroupBuilder displayItems(ItemGroupEvents.ModifyEntries entries) {
        this.entries = Objects.requireNonNull(entries);
        return this;
    }

    /** Registers the completed tab before freeze. Like a vanilla category, a tab with no visible entries is hidden. */
    public CreativeModeTab register() {
        return CustomTabs.register(modId, path, Objects.requireNonNull(title, "tab title"),
                Objects.requireNonNull(icon, "tab icon"), Objects.requireNonNull(entries, "tab entries"));
    }
}
