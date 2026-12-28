package dev.nullman.jukepad.ui;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.imageio.ImageIO;

import dev.nullman.jukepad.Core;
import dev.nullman.jukepad.audio.TestAudio;
import dev.nullman.jukepad.config.Settings;
import dev.nullman.jukepad.config.Settings.Language;
import dev.nullman.jukepad.live.LiveAudio;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

/** Draws the pictures in docs: gradlew test --tests "*ReadmePictures" -Ppreview=docs */
@EnabledIfSystemProperty(named = "jukepad.preview", matches = ".+")
class ReadmePictures {

    private static final int WIDTH = 3840;
    private static final int HEIGHT = 2160;
    private static final List<String> ENGLISH = List.of("Airhorn", "Applause", "Ba dum tss", "Bruh", "Crickets", "Drum roll", "Emotional damage",
            "Metal pipe", "Never Gonna Give You Up", "Record scratch", "Sad trombone", "Vine boom");
    private static final List<String> TURKISH = List.of("Alkış", "Bruh", "Cırcır böceği", "Davul", "Gülme efekti", "Kapı gıcırtısı", "Korna",
            "Metal boru", "Never Gonna Give You Up", "Plak cızırtısı", "Şaşırma sesi", "Vine boom");

    @TempDir
    Path folder;
    private Core core;

    @Test
    void draw() throws Exception {
        draw(Language.ENGLISH, ENGLISH, "");
        draw(Language.TURKISH, TURKISH, "-tr");
    }

    private void draw(Language language, List<String> names, String end) throws Exception {
        Texts.language(language, "");
        Path game = folder.resolve(language.name());
        Path sounds = Files.createDirectories(game.resolve("sounds"));
        for (int i = 0; i < names.size(); i++) {
            TestAudio.speechLike(sounds.resolve(names.get(i) + ".wav"), 1.2 + i * 7 % 11, i);
        }
        core = new Core(game, game.resolve("config")) {
            @Override
            public LiveStatus liveStatus() {
                return new LiveStatus(LiveAudio.State.PLAYING, "Daft Punk - One More Time", levels());
            }

            @Override
            public Voice voice() {
                return Voice.READY;
            }
        };
        core.voice(() -> false, () -> false);
        for (int i = 0; i < 1500 && (core.library().sounds().size() < names.size()
                || core.library().sounds().stream().anyMatch(sound -> core.library().shape(sound.id()) == null)); i++) {
            Thread.sleep(10);
        }
        core.tick();
        for (int i = 0; i < names.size(); i++) {
            Settings.SoundSettings own = core.settingsOf(names.get(i) + ".wav");
            own.onWheel = i % 3 != 1;
            if (i == 0 || i == 7) {
                own.keys.add(i == 0 ? 89 : 90);
            }
        }
        core.settings().together = true;
        Panel panel = new Panel(core, new FakeHost(() -> core));
        play(names.get(7) + ".wav", 1.6);
        play(names.get(5) + ".wav", 0.9);
        save("menu" + end, panel(panel), 680, 320, 2480, 1520);
        panel.openSound(names.get(7) + ".wav");
        save("sound" + end, panel(panel), 680, 320, 2480, 1520);

        WheelView wheel = new WheelView(core);
        ImageDevice picture = null;
        for (int i = 0; i < 14; i++) {
            picture = new ImageDevice(WIDTH, HEIGHT);
            wheel.draw(new Paint(picture, 200), WIDTH, HEIGHT, WIDTH / 2.0 + 240, HEIGHT / 2.0 - 240);
            Thread.sleep(20);
        }
        save("wheel" + end, picture, 1320, 480, 1200, 1200);
    }

    private ImageDevice panel(Panel panel) throws Exception {
        ImageDevice picture = null;
        for (int i = 0; i < 14; i++) {
            picture = new ImageDevice(WIDTH, HEIGHT);
            panel.draw(new Paint(picture, 200), WIDTH, HEIGHT, -1, -1);
            Thread.sleep(20);
        }
        return picture;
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

    private static float[] levels() {
        float[] levels = new float[96];
        for (int i = 0; i < levels.length; i++) {
            levels[i] = (float) (0.06 + 0.3 * Math.pow(Math.abs(Math.sin(i * 0.7) * Math.cos(i * 0.31)), 1.2));
        }
        return levels;
    }

    /** Cuts the part with the menu out and leaves a little of the background around it. */
    private static void save(String name, ImageDevice picture, int x, int y, int width, int height) throws Exception {
        int margin = 60;
        BufferedImage part = picture.image.getSubimage(x - margin, y - margin, width + margin * 2, height + margin * 2);
        ImageIO.write(part, "png", Files.createDirectories(Path.of(System.getProperty("jukepad.preview"))).resolve(name + ".png").toFile());
    }
}
