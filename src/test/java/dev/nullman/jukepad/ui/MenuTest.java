package dev.nullman.jukepad.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import javax.imageio.ImageIO;

import dev.nullman.jukepad.Core;
import dev.nullman.jukepad.audio.TestAudio;
import dev.nullman.jukepad.config.Settings;
import dev.nullman.jukepad.config.Settings.Language;
import dev.nullman.jukepad.download.FakeDownloads;
import dev.nullman.jukepad.live.LiveAudio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Uses the real menu without the game. With -Ppreview=folder it also leaves pictures behind. */
class MenuTest {

    private static final int[][] SIZES = {{1920, 1080}, {1280, 720}, {854, 480}, {2560, 1440}, {3840, 2160}};
    private static final String LONG = "Rick Astley - Never Gonna Give You Up (Official Video) (4K Remaster)";
    private static final String[] NAMES = {"Airhorn", "Bruh", "Çiğköfte reklamı", "Davul", "Emotional Damage", "Gülme efekti", "Kapı gıcırtısı",
            "Metal boru", LONG, "Vine boom", "Şaşırma sesi", "日本語の歌", "Windows XP", "Taco Bell çanı", "Alkış"};

    @TempDir
    Path folder;
    private Core core;
    private Panel panel;
    private Core.LiveStatus live = new Core.LiveStatus(LiveAudio.State.OFF, "", new float[96]);
    private Core.Voice voice = Core.Voice.READY;
    private int width = 1920;
    private int height = 1080;

    private final FakeHost host = new FakeHost(() -> core);

    @BeforeEach
    void setUp() throws Exception {
        Texts.language(Language.TURKISH, "");
        Path sounds = Files.createDirectories(folder.resolve("sounds"));
        for (int i = 0; i < NAMES.length; i++) {
            TestAudio.speechLike(sounds.resolve(NAMES[i] + ".wav"), 0.8 + i * 1.7, i);
        }
        core = new Core(folder, folder.resolve("config")) {
            @Override
            public LiveStatus liveStatus() {
                return live;
            }

            @Override
            public Voice voice() {
                return voice;
            }
        };
        core.voice(() -> false, () -> false);
        for (int i = 0; i < 1500 && (core.library().sounds().isEmpty()
                || core.library().sounds().stream().anyMatch(sound -> core.library().shape(sound.id()) == null)); i++) {
            Thread.sleep(10);
        }
        core.tick();
        int number = 0;
        for (String name : List.of("Airhorn", "Bruh", "Davul", "Emotional Damage", "Metal boru", LONG, "Vine boom", "Şaşırma sesi")) {
            Settings.SoundSettings own = core.settingsOf(name + ".wav");
            own.onWheel = true;
            if (number++ % 3 == 0) {
                own.keys.addAll(number == 1 ? List.of(89) : List.of(224, 226, 30));
            }
        }
        core.settingsOf("Davul.wav").loop = true;
        core.updateCombos();
        panel = new Panel(core, host);
    }

    private ImageDevice draw() {
        return draw(-1, -1);
    }

    private Paint paint(Device device) {
        return new Paint(device, Panel.scaleFor(core, width, height));
    }

    private ImageDevice draw(double mouseX, double mouseY) {
        ImageDevice device = new ImageDevice(width, height);
        panel.draw(paint(device), width, height, mouseX, mouseY);
        return device;
    }

    private void save(String name, ImageDevice device) throws Exception {
        String target = System.getProperty("jukepad.preview");
        if (target != null) {
            ImageIO.write(device.image, "png", Files.createDirectories(Path.of(target)).resolve(name + ".png").toFile());
        }
    }

    private void play(String id, double seconds) throws Exception {
        core.toggle(id);
        for (int i = 0; i < 300 && core.mixer().playing().stream().anyMatch(sound -> sound.length() == 0); i++) {
            Thread.sleep(5);
        }
        for (int i = 0; i < seconds * 50; i++) {
            core.mixer().mixInto(new int[960]);
        }
    }

    private static float[] music() {
        float[] levels = new float[96];
        for (int i = 0; i < 96; i++) {
            levels[i] = (float) Math.abs(0.35 * Math.sin(i * 0.9) + 0.25 * Math.sin(i * 0.23) + 0.12);
        }
        return levels;
    }

    private void use(String key) {
        use(key, false);
    }

    private void use(String key, boolean alternative) {
        draw();
        assertTrue(panel.ui.use(key, alternative), key + " is not there: " + panel.ui.zones().stream().map(zone -> zone.key).toList());
        draw();
    }

    private boolean shows(String key) {
        return panel.ui.zones().stream().anyMatch(zone -> zone.key.equals(key));
    }

    @Test
    void picturesOfEverything() throws Exception {
        for (Language language : List.of(Language.TURKISH, Language.ENGLISH)) {
            Texts.language(language, "");
            for (int[] size : SIZES) {
                if (language == Language.ENGLISH && size[0] != 1920) {
                    continue;
                }
                width = size[0];
                height = size[1];
                String end = "-" + (language == Language.TURKISH ? "tr" : "en") + "-" + width;
                core.mixer().stopAll();
                core.settings().together = true;
                live = new Core.LiveStatus(LiveAudio.State.OFF, "", new float[96]);
                panel = new Panel(core, host);
                draw();
                save("bos-durum" + end, draw());
                play("Metal boru.wav", 5);
                play("Davul.wav", 2);
                live = new Core.LiveStatus(LiveAudio.State.PLAYING, "Rick Astley - Never Gonna Give You Up", music());
                save("calarken" + end, draw());
                panel.openSound(LONG + ".wav");
                draw();
                save("ses" + end, draw());
                FakeDownloads.fill(core.downloads().list());
                panel.openSettings();
                draw();
                save("ayarlar" + end, draw());
                core.downloads().list().clear();
                panel.closeDrawer();

                WheelView wheel = new WheelView(core);
                ImageDevice picture = null;
                for (int i = 0; i < 12; i++) {
                    picture = new ImageDevice(width, height);
                    Paint paint = paint(picture);
                    wheel.draw(paint, width, height, width / 2.0 + 170 * paint.scale(), height / 2.0 - 40 * paint.scale());
                    Thread.sleep(15);
                }
                HudView.draw(core, paint(picture), width, height);
                save("cark" + end, picture);
            }
        }
    }

    @Test
    void bothLanguagesHaveTheSameSentences() {
        Map<String, String> turkish = Texts.load(Language.TURKISH);
        Map<String, String> english = Texts.load(Language.ENGLISH);
        assertEquals(new TreeSet<>(english.keySet()), new TreeSet<>(turkish.keySet()));
        for (String key : english.keySet()) {
            assertEquals(english.get(key).contains("%s"), turkish.get(key).contains("%s"), key);
        }
    }

    @Test
    void languageFollowsTheGameUntilChosen() {
        Texts.language(Language.GAME, "tr_tr");
        assertEquals("Ayarlar", Texts.of("settings"));
        Texts.language(Language.GAME, "de_de");
        assertEquals("Settings", Texts.of("settings"));
        use("settings");
        use("language 1");
        assertEquals("Ayarlar", Texts.of("settings"));
        use("language 2");
        assertEquals("Settings", Texts.of("settings"));
        assertEquals(Language.ENGLISH, core.settings().language);
    }

    @Test
    void largerMenuStillFits() {
        for (Settings.Size size : Settings.Size.values()) {
            core.settings().size = size;
            for (int[] window : new int[][]{{640, 360}, {854, 480}, {1024, 768}, {1920, 1009}, {3440, 1440}}) {
                width = window[0];
                height = window[1];
                panel.openSound("Davul.wav");
                draw();
                panel.openSettings();
                draw();
                panel.closeDrawer();
                draw();
                assertTrue(shows("pad Airhorn.wav"), width + " " + size);
            }
        }
        assertEquals(100, Paint.scaleFor(1920, 1009, 1));
        assertEquals(150, Paint.scaleFor(1920, 1080, 1.5));
        assertEquals(100, Paint.scaleFor(854, 480, 1.5));
        assertEquals(200, Paint.scaleFor(3840, 2160, 1));
    }

    @Test
    void saysWhenSpotifyIsTurnedDown() throws Exception {
        live = new Core.LiveStatus(LiveAudio.State.SILENT, "Rick Astley - Never Gonna Give You Up", new float[96]);
        assertEquals("Spotify çalıyor ama sesi kapalı", LiveStrip.headline(core, live));
        save("canli-kisik", draw());
        live = new Core.LiveStatus(LiveAudio.State.SILENT, "", new float[96]);
        assertEquals("Spotify şu an ses çalmıyor", LiveStrip.headline(core, live));
    }

    @Test
    void aClickPlaysAndTheRightButtonEdits() {
        use("pad Bruh.wav");
        assertTrue(core.mixer().isPlaying("Bruh.wav"));
        use("pad Airhorn.wav");
        assertTrue(core.mixer().isPlaying("Airhorn.wav"));
        assertFalse(core.mixer().isPlaying("Bruh.wav"));
        use("pad Bruh.wav", true);
        assertTrue(panel.isOpen("Bruh.wav"));
        assertFalse(core.mixer().isPlaying("Bruh.wav"));
        use("play");
        assertTrue(core.mixer().isPlaying("Bruh.wav"));
        use("stop_all");
        assertTrue(core.mixer().isIdle());
    }

    @Test
    void neighboursGetDifferentColors() {
        List<Integer> colors = core.library().sounds().stream().map(sound -> core.colorOf(sound.id())).toList();
        for (int i = 1; i < colors.size(); i++) {
            assertNotEquals(colors.get(i - 1), colors.get(i));
        }
        panel.openSound("Bruh.wav");
        use("color 6");
        assertEquals(6, core.colorOf("Bruh.wav"));
    }

    @Test
    void choosingAKeyTakesItFromTheOtherSound() {
        panel.openSound("Bruh.wav");
        use("keys");
        panel.key(89, false, Shortcut.NONE);
        draw();
        panel.keyReleased(89);
        assertEquals(List.of(89), core.settingsOf("Bruh.wav").keys);
        assertEquals(List.of(), core.settingsOf("Airhorn.wav").keys);
        use("keys");
        assertTrue(panel.key(KeyCodes.ESCAPE, false, Shortcut.NONE));
        assertFalse(host.closed);
        assertEquals(List.of(89), core.settingsOf("Bruh.wav").keys);
        use("keys_clear");
        assertEquals(List.of(), core.settingsOf("Bruh.wav").keys);
    }

    @Test
    void searchIgnoresTurkishLettersAndOffersADownload() throws Exception {
        draw();
        panel.type("s");
        panel.type("asirma");
        save("arama", draw());
        assertTrue(shows("pad Şaşırma sesi.wav"));
        assertFalse(shows("pad Bruh.wav"));
        assertTrue(shows("offer"));
        panel.key(KeyCodes.ENTER, false, Shortcut.NONE);
        draw();
        panel.key(KeyCodes.ENTER, false, Shortcut.NONE);
        assertTrue(core.mixer().isPlaying("Şaşırma sesi.wav"));
        panel.key(KeyCodes.ESCAPE, false, Shortcut.NONE);
        draw();
        assertFalse(host.closed);
        assertTrue(shows("pad Bruh.wav"));
        panel.key(KeyCodes.ESCAPE, false, Shortcut.NONE);
        assertTrue(host.closed);
    }

    @Test
    void aPastedLinkCanBeDownloaded() throws Exception {
        draw();
        panel.key(25, false, Shortcut.PASTE);
        save("link", draw());
        assertTrue(shows("download"));
        assertTrue(shows("offer"));
        assertFalse(shows("pad Bruh.wav"));
    }

    @Test
    void newNameStaysWithTheSound() {
        panel.openSound("Bruh.wav");
        use("name");
        panel.type("Yeni ad");
        panel.openSound("Airhorn.wav");
        draw();
        assertEquals("Yeni ad", core.settingsOf("Bruh.wav").name);
        assertEquals("", core.settingsOf("Airhorn.wav").name);
        core.saveNow();
        assertTrue(Files.exists(folder.resolve("config/settings.json")));
    }

    @Test
    void deletingAsksOnceMore() throws Exception {
        Path file = folder.resolve("sounds/Bruh.wav");
        core.settings().size = Settings.Size.NORMAL;
        panel.openSound("Bruh.wav");
        use("delete");
        assertTrue(Files.exists(file));
        use("delete");
        for (int i = 0; i < 300 && core.library().find("Bruh.wav").isPresent(); i++) {
            Thread.sleep(10);
        }
        assertFalse(Files.exists(file));
        draw();
        assertFalse(shows("pad Bruh.wav"));
    }

    @Test
    void droppedFilesAreCopied() throws Exception {
        Path other = Files.createDirectories(folder.resolve("other"));
        TestAudio.speechLike(other.resolve("Bruh.wav"), 1, 3);
        Files.writeString(other.resolve("list.txt"), "no sound");
        core.addFiles(List.of(other.resolve("Bruh.wav"), other.resolve("list.txt")));
        for (int i = 0; i < 300 && core.library().find("Bruh (2).wav").isEmpty(); i++) {
            Thread.sleep(10);
        }
        assertTrue(core.library().find("Bruh (2).wav").isPresent());
        assertTrue(Files.exists(other.resolve("Bruh.wav")));
        assertEquals("jukepad.notice.unsupported", core.nextNotice().key());
    }

    @Test
    void everythingWorksWithTheKeyboard() {
        draw();
        Set<String> reached = new TreeSet<>();
        for (int i = 0; i < 60; i++) {
            panel.key(KeyCodes.TAB, false, Shortcut.NONE);
            draw();
            reached.add(panel.ui.marked());
        }
        assertTrue(reached.containsAll(Set.of("search", "settings", "close", "live", "source 1", "pad Bruh.wav", "others_volume")), reached.toString());
        panel.key(KeyCodes.RIGHT, false, Shortcut.NONE);
        panel.key(KeyCodes.RIGHT, false, Shortcut.NONE);
        draw();
        panel.key(KeyCodes.ENTER, false, Shortcut.NONE);
        assertTrue(core.mixer().isPlaying(core.library().sounds().get(1).id()));
    }

    @Test
    void warnsWhenNobodyCanHear() throws Exception {
        for (Core.Voice state : Core.Voice.values()) {
            voice = state;
            save("durum-" + state, draw());
        }
        voice = Core.Voice.AWAY;
        core.toggle("Bruh.wav");
        assertTrue(core.mixer().isIdle());
        assertEquals("jukepad.notice.away", core.nextNotice().key());
    }

    @Test
    void emptyFolderShowsTheWay() throws Exception {
        Core empty = new Core(folder.resolve("none"), folder.resolve("none/config"));
        for (int i = 0; i < 300 && !empty.library().isScanned(); i++) {
            Thread.sleep(10);
        }
        panel = new Panel(empty, host);
        save("bos", draw());
        assertTrue(shows("empty_folder"));
    }
}
