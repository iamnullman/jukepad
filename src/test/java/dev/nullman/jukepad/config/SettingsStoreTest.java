package dev.nullman.jukepad.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsStoreTest {

    @TempDir
    Path folder;

    @Test
    void comesBackAsSaved() {
        Path file = folder.resolve("deep/settings.json");
        SettingsStore store = new SettingsStore(file);
        Settings.SoundSettings sound = new Settings.SoundSettings();
        sound.keys.addAll(List.of(224, 30));
        sound.volume = 1.5f;
        store.get().sounds.put("ağla.mp3", sound);
        store.get().hud = Settings.Corner.OFF;
        assertTrue(store.save());
        Settings again = new SettingsStore(file).get();
        assertEquals(List.of(224, 30), again.sounds.get("ağla.mp3").keys);
        assertEquals(1.5f, again.sounds.get("ağla.mp3").volume);
        assertEquals(Settings.Corner.OFF, again.hud);
    }

    @Test
    void missingAndWrongValuesAreRepaired() throws Exception {
        Path file = folder.resolve("settings.json");
        Files.writeString(file, "{\"ownVolume\": 900, \"hud\": \"MIDDLE\", \"maxMinutes\": -4, \"sounds\": {\"a.mp3\": {\"loop\": true}, \"b.mp3\": null}}");
        Settings settings = new SettingsStore(file).get();
        assertEquals(2, settings.ownVolume);
        assertEquals(0.6f, settings.othersVolume);
        assertEquals(Settings.Corner.TOP_LEFT, settings.hud);
        assertEquals(1, settings.maxMinutes);
        assertEquals(1, settings.sounds.get("a.mp3").volume);
        assertEquals(1, settings.sounds.size());
    }

    @Test
    void brokenFileIsKeptAsBackup() throws Exception {
        Path file = folder.resolve("settings.json");
        Files.writeString(file, "{ broken");
        SettingsStore store = new SettingsStore(file);
        assertTrue(store.save());
        try (Stream<Path> files = Files.list(folder)) {
            Path backup = files.filter(path -> path.toString().endsWith(".bak")).findFirst().orElseThrow();
            assertEquals("{ broken", Files.readString(backup));
        }
    }
}
