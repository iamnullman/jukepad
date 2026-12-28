package dev.nullman.jukepad.audio;

/** Turns mono audio of any rate into 48 kHz, piece by piece. */
final class Resampler {

    static final int RATE = 48_000;
    private static final int TAPS = 16;
    private static final int PHASES = 256;

    private final double step;
    private final float[][] filter;
    private float[] pending = new float[TAPS];
    private int filled = TAPS / 2 - 1;
    private double position;

    Resampler(int sourceRate) {
        step = (double) sourceRate / RATE;
        double cutoff = Math.min(1, 1 / step);
        filter = new float[PHASES + 1][TAPS];
        for (int phase = 0; phase <= PHASES; phase++) {
            double sum = 0;
            double[] row = new double[TAPS];
            for (int tap = 0; tap < TAPS; tap++) {
                double x = tap - (TAPS / 2 - 1) - (double) phase / PHASES;
                double sinc = x == 0 ? 1 : Math.sin(Math.PI * x * cutoff) / (Math.PI * x * cutoff);
                double window = Math.abs(x) >= TAPS / 2.0 ? 0 : 0.5 + 0.5 * Math.cos(Math.PI * x / (TAPS / 2.0));
                row[tap] = sinc * window;
                sum += row[tap];
            }
            for (int tap = 0; tap < TAPS; tap++) {
                filter[phase][tap] = (float) (row[tap] / sum);
            }
        }
    }

    short[] process(float[] input, int count) {
        if (step == 1) {
            short[] out = new short[count];
            for (int i = 0; i < count; i++) {
                out[i] = clamp(input[i]);
            }
            return out;
        }
        if (pending.length < filled + count) {
            pending = java.util.Arrays.copyOf(pending, filled + count);
        }
        System.arraycopy(input, 0, pending, filled, count);
        filled += count;
        int possible = (int) Math.max(0, Math.ceil((filled - TAPS + 1 - position) / step));
        short[] out = new short[possible];
        int written = 0;
        while (written < possible && (int) position + TAPS <= filled) {
            int base = (int) position;
            float[] row = filter[(int) ((position - base) * PHASES + 0.5)];
            float value = 0;
            for (int tap = 0; tap < TAPS; tap++) {
                value += pending[base + tap] * row[tap];
            }
            out[written++] = clamp(value);
            position += step;
        }
        int used = Math.min((int) position, filled);
        System.arraycopy(pending, used, pending, 0, filled - used);
        filled -= used;
        position -= used;
        return written == possible ? out : java.util.Arrays.copyOf(out, written);
    }

    /** The last samples still waiting for a neighbour. */
    short[] finish() {
        return step == 1 ? new short[0] : process(new float[TAPS / 2], TAPS / 2);
    }

    private static short clamp(float value) {
        return (short) Math.clamp(Math.round(value), Short.MIN_VALUE, Short.MAX_VALUE);
    }
}
