package dev.nullman.jukepad.audio;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MixerTest {

    @TempDir
    Path folder;
    private final List<String> failures = new CopyOnWriteArrayList<>();
    private final Mixer mixer = new Mixer(new ClipCache(), failures::add);

    private void waitUntilRead(String id) throws InterruptedException {
        for (int i = 0; i < 500; i++) {
            if (mixer.playing().stream().anyMatch(playing -> playing.id().equals(id) && playing.length() > 0)) {
                return;
            }
            Thread.sleep(5);
        }
        throw new AssertionError(id + " was not read");
    }

    @Test
    void loopHasNoGap() throws Exception {
        Path file = TestAudio.wav(folder.resolve("a.wav"), 48_000, 1, 0.0211, 0, 1000);
        mixer.toggle("a", file, 1, true, false);
        waitUntilRead("a");
        for (int block = 0; block < 50; block++) {
            int[] out = new int[960];
            assertTrue(mixer.mixInto(out));
            for (int sample : out) {
                assertEquals(1000, sample);
            }
        }
    }

    @Test
    void addsBeforeCutting() throws Exception {
        Path loud = TestAudio.wav(folder.resolve("a.wav"), 48_000, 1, 1, 0, 30_000);
        Path negative = TestAudio.wav(folder.resolve("b.wav"), 48_000, 1, 1, 0, -30_000);
        mixer.toggle("a", loud, 1, false, true);
        mixer.toggle("b", loud, 1, false, true);
        mixer.toggle("c", negative, 1, false, true);
        for (String id : List.of("a", "b", "c")) {
            waitUntilRead(id);
        }
        int[] out = new int[960];
        mixer.mixInto(out);
        assertEquals(30_000, Mixer.toSamples(out, 1)[100]);
    }

    @Test
    void secondPressStopsAndNewSoundReplaces() throws Exception {
        Path file = TestAudio.wav(folder.resolve("a.wav"), 48_000, 1, 1, 0, 100);
        assertTrue(mixer.toggle("a", file, 1, false, false));
        assertFalse(mixer.toggle("a", file, 1, false, false));
        assertTrue(mixer.isIdle());
        mixer.toggle("a", file, 1, false, false);
        mixer.toggle("b", file, 1, false, false);
        assertEquals(List.of("b"), mixer.playing().stream().map(Mixer.Playing::id).toList());
    }

    @Test
    void startingNeverWaitsForTheFile() throws Exception {
        Path file = TestAudio.wav(folder.resolve("long.wav"), 44_100, 2, 240, 440, 8000);
        long slowest = 0;
        for (int i = 0; i < 20; i++) {
            long before = System.nanoTime();
            mixer.toggle("long", file, 1, false, false);
            slowest = Math.max(slowest, System.nanoTime() - before);
        }
        assertTrue(slowest < 20_000_000, "took " + slowest / 1e6 + " ms");
        mixer.toggle("long", file, 1, false, false);
        long before = System.nanoTime();
        while (!mixer.mixInto(new int[960])) {
            Thread.sleep(1);
        }
        assertTrue(System.nanoTime() - before < 1_000_000_000L);
    }

    @Test
    void brokenFileIsReportedOnceAndRemoved() throws Exception {
        Path file = Files.writeString(folder.resolve("a.mp3"), "not audio");
        mixer.toggle("a", file, 1, true, false);
        for (int i = 0; i < 300 && !mixer.isIdle(); i++) {
            mixer.mixInto(new int[960]);
            Thread.sleep(5);
        }
        assertTrue(mixer.isIdle());
        assertEquals(List.of("a"), failures);
    }

    @Test
    void menuCanReadWhileOthersChange() throws Exception {
        Path file = TestAudio.wav(folder.resolve("a.wav"), 48_000, 1, 0.05, 0, 100);
        List<Throwable> problems = new CopyOnWriteArrayList<>();
        List<Thread> threads = new ArrayList<>();
        long end = System.nanoTime() + 500_000_000L;
        for (int t = 0; t < 4; t++) {
            int number = t;
            threads.add(Thread.ofPlatform().start(() -> {
                try {
                    for (int i = 0; System.nanoTime() < end; i++) {
                        switch (number) {
                            case 0 -> mixer.toggle("s" + i % 7, file, 1, i % 2 == 0, true);
                            case 1 -> mixer.playing().forEach(Mixer.Playing::progress);
                            case 2 -> mixer.mixInto(new int[960]);
                            default -> mixer.keepOnly(List.of("s1", "s2", "s3"));
                        }
                    }
                } catch (Throwable problem) {
                    problems.add(problem);
                }
            }));
        }
        for (Thread thread : threads) {
            thread.join();
        }
        assertEquals(List.of(), problems);
    }
}
