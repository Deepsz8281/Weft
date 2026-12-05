package dev.weft.api.config;

import com.mojang.serialization.Codec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ConfigFileTest {
    private record Settings(int intensity) {}

    private static final Codec<Settings> CODEC = Codec.intRange(1, 99).xmap(Settings::new, Settings::intensity);

    @TempDir Path directory;

    @Test void readsEditsAndKeepsTheLastValidValueAcrossInvalidEditsAndDeletion() throws Exception {
        var path = directory.resolve("settings.json");
        var config = ConfigFile.open(path, CODEC, new Settings(7));
        assertEquals("7\n", Files.readString(path));
        assertEquals(new Settings(7), config.get());
        var time = Files.getLastModifiedTime(path);
        Files.writeString(path, "8\n");
        Files.setLastModifiedTime(path, time);
        assertEquals(new Settings(8), config.get()); // same size and timestamp
        for (String invalid : new String[]{"", "9 /* not strict JSON */", "100", "{"}) {
            Files.writeString(path, invalid);
            assertEquals(new Settings(8), config.get());
            assertEquals(invalid, Files.readString(path));
        }
        Files.delete(path);
        assertEquals(new Settings(8), config.get());
        Files.writeString(path, "42");
        assertEquals(new Settings(42), config.get());
    }

    @Test void leavesAnExistingInvalidFileAndChecksDefaultsAndNames() throws Exception {
        var path = ConfigFile.filePath(directory, "settings");
        Files.writeString(path, "not valid");
        assertEquals(new Settings(7), ConfigFile.open(path, CODEC, new Settings(7)).get());
        assertEquals("not valid", Files.readString(path));
        assertThrows(IllegalArgumentException.class, () -> ConfigFile.open(path, CODEC, new Settings(100)));
        assertThrows(IllegalArgumentException.class, () -> ConfigFile.filePath(directory, "../settings"));
    }
}
