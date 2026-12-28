package dev.nullman.jukepad.live;

/** Brings quiet and loud music to the same loudness, whatever volume the user listens at. */
final class Leveler {

    private static final double TARGET = 0.1;
    private static final double SILENCE = 0.00004;
    private static final double MAX_GAIN = 200;
    private static final double MIN_GAIN = 0.1;
    private static final double MEMORY = 48_000 * 4.0;
    private static final double FOLLOW = 48_000 * 0.4;
    private static final double PEAK = 0.9;

    private double power;
    private double heard;
    private double gain = 1;

    void process(float[] samples, int count, boolean enabled) {
        if (count == 0) {
            return;
        }
        double sum = 0;
        double peak = 0;
        for (int i = 0; i < count; i++) {
            sum += (double) samples[i] * samples[i];
            peak = Math.max(peak, Math.abs(samples[i]));
        }
        double from = gain;
        if (!enabled) {
            gain = 1;
        } else if (Math.sqrt(sum / count) > SILENCE) {
            // The first moments count fully, so a new song is right almost at once.
            boolean first = heard == 0;
            heard = Math.min(MEMORY, heard + count);
            power += (sum / count - power) * Math.min(1, count / heard);
            double wanted = Math.clamp(TARGET / Math.sqrt(power), MIN_GAIN, MAX_GAIN);
            gain = first ? wanted : gain + (wanted - gain) * Math.min(1, count / FOLLOW);
            if (first) {
                from = gain;
            }
        }
        if (peak * Math.max(from, gain) > PEAK) {
            gain = Math.min(gain, PEAK / peak);
            from = Math.min(from, PEAK / peak);
        }
        for (int i = 0; i < count; i++) {
            samples[i] = (float) Math.clamp(samples[i] * (from + (gain - from) * i / count), -1, 1);
        }
    }

    double gain() {
        return gain;
    }
}
