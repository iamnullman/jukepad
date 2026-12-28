package dev.nullman.jukepad.live;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LivePartsTest {

    private static double loudnessAfter(double volume, double seconds) {
        Leveler leveler = new Leveler();
        float[] block = new float[480];
        double sum = 0;
        int blocks = (int) (seconds * 100);
        for (int b = 0; b < blocks; b++) {
            for (int i = 0; i < block.length; i++) {
                block[i] = (float) (volume * Math.sin((b * 480 + i) * 0.05));
            }
            leveler.process(block, block.length, true);
            if (b >= blocks - 50) {
                for (float sample : block) {
                    assertTrue(Math.abs(sample) <= 1);
                    sum += sample * sample;
                }
            }
        }
        return Math.sqrt(sum / (50 * 480));
    }

    @Test
    void quietAndLoudMusicEndUpEquallyLoud() {
        for (double volume : new double[]{0.002, 0.02, 0.2, 1}) {
            assertEquals(0.1, loudnessAfter(volume, 1), 0.02, "at " + volume);
        }
    }

    @Test
    void suddenLoudPartIsNotCut() {
        Leveler leveler = new Leveler();
        float[] block = new float[480];
        for (int b = 0; b < 300; b++) {
            float volume = b < 200 ? 0.01f : 1;
            for (int i = 0; i < 480; i++) {
                block[i] = volume * (float) Math.sin((b * 480 + i) * 0.05);
            }
            leveler.process(block, 480, true);
            for (float sample : block) {
                assertTrue(Math.abs(sample) <= 0.91, "peak " + sample + " in block " + b);
            }
        }
    }

    @Test
    void silenceIsNotTurnedUp() {
        Leveler leveler = new Leveler();
        for (int b = 0; b < 500; b++) {
            leveler.process(new float[480], 480, true);
        }
        assertEquals(1, leveler.gain());
    }

    @Test
    void ringWaitsAndNeverFallsFarBehind() {
        SampleRing ring = new SampleRing();
        float[] data = new float[480];
        java.util.Arrays.fill(data, 0.5f);
        ring.write(data, 480);
        assertFalse(ring.mixInto(new int[960], 1));
        for (int i = 0; i < 100; i++) {
            ring.write(data, 480);
        }
        int blocks = 0;
        int[] block = new int[960];
        while (ring.mixInto(block, 1)) {
            blocks++;
        }
        assertTrue(blocks * 20 <= 200, blocks * 20 + " ms were waiting");
        assertEquals(blocks * (int) (0.5f * Short.MAX_VALUE), block[0]);
    }
}
