package dev.weft.impl.datagen;

import dev.weft.api.datagen.DatagenInitializer;
import dev.weft.impl.itemgroup.ItemAssets;
import dev.weft.loader.WeftLog;
import dev.weft.loader.launch.Entrypoints;
import net.minecraft.data.registries.VanillaRegistries;

import java.io.IOException;
import java.nio.file.Path;

/** Loader bridge. Only called by the headless launcher, not a mod entrypoint. */
public final class DatagenRunner {
    private DatagenRunner() {}

    public static void run(Path destination) throws IOException {
        String mod = Entrypoints.dataGenerationMod(DatagenRunner.class);
        var output = new ResourceWriter(mod, VanillaRegistries::createLookup);
        for (var item : ItemAssets.forMod(mod)) {
            String path = item.id().getPath();
            output.generatedItemModel(path, output.id("item/" + path));
            output.translation("en_us", item.translationKey(), item.englishName());
        }
        Entrypoints.runDataGeneration(DatagenRunner.class, DatagenInitializer.class, generator -> generator.generate(output));
        int count = output.write(destination);
        WeftLog.info("Datagen for '" + mod + "': " + count + " resource(s) -> " + destination);
    }
}
