package dev.weft.testmod;

import dev.weft.api.DedicatedServerModInitializer;
import dev.weft.api.registry.RegistryHelper;
import net.minecraft.world.item.Item;

public final class TestModDedicated implements DedicatedServerModInitializer {
    @Override public void onInitializeServer() {
        try {
            RegistryHelper.registerItem(TestMod.ID, "too_late", new Item.Properties());
            throw new AssertionError("Late registration did not fail");
        } catch (IllegalStateException expected) {
            if (!expected.getMessage().contains("'testmod'") || !expected.getMessage().contains("frozen")) throw expected;
            TestMod.LOGGER.info("[Weft Test] dedicated initializer; late-registration diagnostic OK: {}", expected.getMessage());
        }
    }
}
