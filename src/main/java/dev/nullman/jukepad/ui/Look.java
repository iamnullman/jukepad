package dev.nullman.jukepad.ui;

/** The colours of the menu. Everything is grey except the sounds, which have their own colours, and the live signal. */
final class Look {

    static final int PANEL = 0xFF0C0C0E;
    static final int PAD = 0xFF161619;
    static final int RAISED = 0xFF202024;
    static final int HOVER = 0xFF2C2C31;
    static final int LINE = 0x14FFFFFF;
    static final int STRONG_LINE = 0x30FFFFFF;
    static final int MUTED = 0xFF85858F;
    static final int SOFT = 0xFFA6A6AF;
    static final int TEXT = 0xFFF5F5F6;

    static final int LIVE = 0xFFFF5D55;
    static final int WARNING = 0xFFF3BE52;

    /** Equally bright, so every one of them carries dark text. */
    private static final int[] SOUNDS = {0xFFFF8A7C, 0xFFFBA95B, 0xFFF3CD52, 0xFF7CDF81, 0xFF60DBD4, 0xFF67B9FB, 0xFFB298F9, 0xFFF88BC1};

    private Look() {
    }

    static int sound(int number) {
        return SOUNDS[Math.floorMod(number, SOUNDS.length)];
    }

    static int alpha(int color, double opacity) {
        return (int) Math.round((color >>> 24) * Math.clamp(opacity, 0, 1)) << 24 | color & 0xFFFFFF;
    }

    static int mix(int from, int to, double amount) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int a = from >>> shift & 0xFF;
            int b = to >>> shift & 0xFF;
            out |= (int) Math.round(a + (b - a) * amount) << shift;
        }
        return out;
    }
}
