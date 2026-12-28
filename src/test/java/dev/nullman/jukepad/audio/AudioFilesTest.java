package dev.nullman.jukepad.audio;

import java.nio.file.Path;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AudioFilesTest {

    @TempDir
    Path folder;

    private static short[] readAll(Path file) throws Exception {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        AudioFiles.read(file, samples -> {
            for (short sample : samples) {
                out.write(sample);
                out.write(sample >> 8);
            }
            return true;
        });
        byte[] bytes = out.toByteArray();
        short[] all = new short[bytes.length / 2];
        for (int i = 0; i < all.length; i++) {
            all[i] = (short) (bytes[i * 2] & 0xFF | bytes[i * 2 + 1] << 8);
        }
        return all;
    }

    @Test
    void otherRatesKeepPitchAndLength() throws Exception {
        for (int rate : new int[]{8_000, 22_050, 44_100, 48_000, 96_000}) {
            short[] samples = readAll(TestAudio.wav(folder.resolve(rate + ".wav"), rate, 2, 2, 1000, 10_000));
            assertEquals(96_000, samples.length, 20, "length at " + rate);
            double worst = IntStream.range(1000, 95_000)
                    .mapToDouble(i -> Math.abs(samples[i] - 10_000 * Math.sin(2 * Math.PI * 1000 * i / 48_000)))
                    .max().orElseThrow();
            assertTrue(worst < 250, "error " + worst + " at " + rate);
        }
    }

    @Test
    void shapeFollowsTheLoudness() throws Exception {
        Shape shape = Shape.of(TestAudio.wav(folder.resolve("a.wav"), 48_000, 1, 1.5, 440, 5000));
        assertEquals(1.5, shape.seconds(), 0.01);
        assertEquals(Shape.BARS, shape.bars().length);
        assertTrue(shape.bars()[80] > 100);
    }
}
