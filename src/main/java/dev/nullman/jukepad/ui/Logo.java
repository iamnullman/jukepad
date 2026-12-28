package dev.nullman.jukepad.ui;

/** A pad grid that shows a note, as in tools/Assets.java. */
final class Logo {

    private static final String[] ROWS = {".aaaa", ".a..b", ".a..b", "cc.bb", "cc.bb"};

    private Logo() {
    }

    static void draw(Paint paint, double x, double y) {
        double step = 5;
        for (int row = 0; row < ROWS.length; row++) {
            for (int column = 0; column < ROWS.length; column++) {
                int color = switch (ROWS[row].charAt(column)) {
                    case 'a' -> 0xFFFF8A65;
                    case 'b' -> 0xFFF2C14B;
                    case 'c' -> 0xFF5CC8F2;
                    default -> Look.HOVER;
                };
                paint.round(x + column * step, y + row * step, 4, 4, 1, color);
            }
        }
    }
}
