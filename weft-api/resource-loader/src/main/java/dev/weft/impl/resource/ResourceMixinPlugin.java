package dev.weft.impl.resource;

import dev.weft.loader.launch.Entrypoints;
import dev.weft.loader.mod.ModMetadata;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public final class ResourceMixinPlugin implements IMixinConfigPlugin {
    static boolean fabricOwnsPacks(List<ModMetadata> mods) {
        return mods.stream().anyMatch(mod -> mod.fabric() != null && mod.id().equals("fabric-resource-loader-v1"));
    }

    @Override public List<String> getMixins() {
        // Only look up the optional target when its Fabric module was selected for this launch.
        return fabricOwnsPacks(Entrypoints.activeMods(ResourceMixinPlugin.class)) ? List.of("FabricModPacksMixin") : List.of();
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) { return true; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
