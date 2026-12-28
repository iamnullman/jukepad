package dev.nullman.jukepad.audio;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The outline of a sound for the menu: its loudness in equal steps, and how long it is. */
public record Shape(float seconds, byte[] bars) {

    public static final int BARS = 160;
    private static final int STEP = 480;

    public static Shape of(Path file) throws IOException {
        List<Integer> peaks = new ArrayList<>();
        int[] state = new int[2];
        long[] total = new long[1];
        AudioFiles.read(file, samples -> {
            for (short sample : samples) {
                state[0] = Math.max(state[0], Math.abs(sample));
                if (++state[1] == STEP) {
                    peaks.add(state[0]);
                    state[0] = 0;
                    state[1] = 0;
                }
            }
            total[0] += samples.length;
            return !Thread.currentThread().isInterrupted() && total[0] < (long) ClipCache.MAX_MINUTES * 60 * Resampler.RATE;
        });
        if (peaks.isEmpty()) {
            peaks.add(state[0]);
        }
        return new Shape((float) total[0] / Resampler.RATE, bars(peaks));
    }

    private static byte[] bars(List<Integer> peaks) {
        double[] bars = new double[BARS];
        double loudest = 1;
        for (int i = 0; i < BARS; i++) {
            int from = (int) ((long) i * peaks.size() / BARS);
            int to = Math.max(from + 1, (int) ((long) (i + 1) * peaks.size() / BARS));
            double sum = 0;
            for (int p = from; p < to; p++) {
                sum += peaks.get(p);
            }
            bars[i] = sum / (to - from);
            loudest = Math.max(loudest, bars[i]);
        }
        byte[] out = new byte[BARS];
        for (int i = 0; i < BARS; i++) {
            out[i] = (byte) Math.round(bars[i] / loudest * 127);
        }
        return out;
    }
}
