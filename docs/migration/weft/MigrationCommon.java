package migration.weft;

import com.mojang.serialization.Codec;
import dev.weft.api.config.ConfigFile;
import dev.weft.api.datagen.DataOutput;
import dev.weft.api.event.ListenerHandle;
import dev.weft.api.itemgroup.ItemTabs;
import dev.weft.api.itemgroup.ModItems;
import dev.weft.api.lifecycle.ServerTickEvents;
import dev.weft.api.loader.ModContext;
import dev.weft.api.networking.RecordPayload;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.storage.loot.LootTable;

final class MigrationCommon {
    // measure: context
    static void describe(ModContext mod) {
        System.out.println(mod.mod().name() + " " + mod.id("ruby") + " " + mod.gameDir() + " " + mod.side());
    }
    // end measure

    // measure: item
    static Item item(ModContext mod) {
        return ModItems.register(mod, "ruby", ItemTabs.INGREDIENTS, "Ruby");
    }
    // end measure

    // measure: event
    static ListenerHandle watch(Runnable report) {
        return ServerTickEvents.END_SERVER_TICK.listen(server -> report.run());
    }
    // end measure

    // measure: networking
    record Pulse(int value) {}
    static RecordPayload.ToClient<Pulse> pulse;

    static void registerWire(ModContext mod) {
        pulse = RecordPayload.toClient(mod.id("pulse"), ByteBufCodecs.VAR_INT.map(Pulse::new, Pulse::value));
    }

    static void send(ServerPlayer player, int value) {
        pulse.send(player, new Pulse(value));
    }
    // end measure

    // measure: config
    record Settings(int intensity) {}
    static final Codec<Settings> SETTINGS = Codec.intRange(1, 99).xmap(Settings::new, Settings::intensity);
    static final Settings DEFAULTS = new Settings(7);

    static ConfigFile<Settings> config(ModContext mod) {
        return ConfigFile.open(mod, "settings", SETTINGS, DEFAULTS);
    }
    // end measure

    // measure: datagen
    static void datagen(DataOutput out, Item ruby, Recipe<?> recipe, LootTable loot) {
        out.recipe("ruby", recipe);
        out.lootTable("ruby", loot);
        out.itemTag("rubies", ruby);
    }
    // end measure
}
