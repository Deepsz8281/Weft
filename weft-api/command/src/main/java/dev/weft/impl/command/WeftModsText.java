package dev.weft.impl.command;

import dev.weft.api.loader.ModInfo;
import dev.weft.api.loader.WeftLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

/** Chat lines for {@code /weft mods}, shared by the client and the dedicated-server command. */
public final class WeftModsText {
    private WeftModsText() {}

    /** A heading followed by one line per active mod, in initialization order. */
    public static List<Component> lines() {
        List<ModInfo> mods = WeftLoader.getMods();
        var lines = new ArrayList<Component>(mods.size() + 1);
        lines.add(Component.literal(mods.size() + " active mod(s):").withStyle(ChatFormatting.GOLD));
        for (ModInfo mod : mods) {
            lines.add(line(mod));
        }
        return lines;
    }

    static Component line(ModInfo mod) {
        MutableComponent line = Component.literal(" " + mod.id()).withStyle(ChatFormatting.WHITE)
                .append(Component.literal(" " + mod.version()).withStyle(ChatFormatting.GRAY));
        if (!mod.name().equals(mod.id())) {
            line.append(Component.literal(" (" + mod.name() + ")").withStyle(ChatFormatting.DARK_GRAY));
        }
        mod.bundledBy().ifPresent(parent ->
                line.append(Component.literal(" – bundled by " + parent).withStyle(ChatFormatting.DARK_GRAY)));
        return line;
    }
}
