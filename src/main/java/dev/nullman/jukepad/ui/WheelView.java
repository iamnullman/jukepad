package dev.nullman.jukepad.ui;

import java.util.List;

import dev.nullman.jukepad.Core;
import dev.nullman.jukepad.audio.Mixer;
import dev.nullman.jukepad.audio.Shape;
import dev.nullman.jukepad.library.Sound;

/** Eight sounds around the mouse: hold the key, point, let go. */
public final class WheelView {

    private static final int SLOTS = 8;
    private static final double OUTER = 256;
    private static final double INNER = 98;
    private static final double GAP = 6;
    /** The edge of a piece in the colour of its sound. */
    private static final double EDGE = 5;

    private final Core core;
    private final long opened = System.currentTimeMillis();
    private final double[] lit = new double[SLOTS];
    private long lastFrame = opened;
    private int page;

    public WheelView(Core core) {
        this.core = core;
    }

    private int pages() {
        return Math.max(1, Math.ceilDiv(core.wheel().size(), SLOTS));
    }

    private List<Sound> shown() {
        List<Sound> all = core.wheel();
        page = Math.min(page, pages() - 1);
        return all.subList(page * SLOTS, Math.min(all.size(), (page + 1) * SLOTS));
    }

    private static int slots(int sounds) {
        return Math.clamp(sounds, 4, SLOTS);
    }

    /** The slot the mouse points at, or -1 in the middle. Going past the rim still counts. */
    private static int slot(double dx, double dy, int slots) {
        if (Math.hypot(dx, dy) < INNER) {
            return -1;
        }
        double turn = Math.toDegrees(Math.atan2(dx, -dy)) + 180.0 / slots;
        return (int) (((turn % 360) + 360) % 360 / (360.0 / slots));
    }

    public void draw(Paint paint, int width, int height, double mouseX, double mouseY) {
        double scale = paint.scale();
        double cx = width / scale / 2;
        double cy = height / scale / 2;
        double outer = Math.min(OUTER, cy - 16);
        List<Sound> sounds = shown();
        int slots = slots(sounds.size());
        int pointed = slot(mouseX / scale - cx, mouseY / scale - cy, slots);
        long now = System.currentTimeMillis();
        double passed = Math.min(100, now - lastFrame) / 1000.0;
        lastFrame = now;
        double open = 1 - Math.pow(1 - Math.min(1, (now - opened) / 130.0), 3);
        double size = 0.9 + 0.1 * open;
        double span = 360.0 / slots;
        List<Mixer.Playing> playing = core.mixer().playing();

        for (int i = 0; i < slots; i++) {
            boolean used = i < sounds.size();
            lit[i] += ((i == pointed && used ? 1 : 0) - lit[i]) * Math.min(1, passed * 22);
            double angle = i * span;
            if (!used) {
                paint.sector(cx, cy, INNER, outer, angle, span, GAP, Look.alpha(Look.PANEL, open * 0.4));
                continue;
            }
            Sound sound = sounds.get(i);
            int color = Look.sound(core.colorOf(sound.id()));
            boolean sounding = isPlaying(playing, sound.id());
            int back = Look.mix(sounding ? Look.mix(Look.PANEL, color, 0.34) : Look.PANEL, color, lit[i]);
            paint.sector(cx, cy, INNER, outer, angle, span, GAP, Look.alpha(back, open * 0.92));
            paint.sector(cx, cy, outer - EDGE, outer, angle, span, GAP, Look.alpha(color, open));
            if (sounding) {
                paint.sector(cx, cy, outer + 6, outer + 9, angle, span, GAP, Look.alpha(color, open));
            }
            double middle = (INNER + outer) / 2 * size;
            double x = cx + Math.sin(Math.toRadians(angle)) * middle;
            double y = cy - Math.cos(Math.toRadians(angle)) * middle;
            List<String> lines = paint.lines(Face.BOLD, core.nameOf(sound), 106, 3);
            double at = y - lines.size() * 9.5;
            for (String line : lines) {
                paint.centered(Face.BOLD, line, x, at, Look.alpha(Look.mix(Look.TEXT, Look.PANEL, lit[i]), open));
                at += 19;
            }
        }
        drawMiddle(paint, cx, cy, sounds, pointed, playing, open);
    }

    private static boolean isPlaying(List<Mixer.Playing> playing, String id) {
        return playing.stream().anyMatch(sound -> sound.id().equals(id));
    }

    private void drawMiddle(Paint paint, double cx, double cy, List<Sound> sounds, int pointed, List<Mixer.Playing> playing, double open) {
        paint.sector(cx, cy, 0, INNER - GAP, 0, 360, 0, Look.alpha(Look.PANEL, open * 0.92));
        int text = Look.alpha(Look.TEXT, open);
        int soft = Look.alpha(Look.SOFT, open);
        if (core.wheel().isEmpty()) {
            words(paint, "wheel.empty", cx, cy, 5, text);
            return;
        }
        if (pointed >= 0 && pointed < sounds.size()) {
            Sound sound = sounds.get(pointed);
            Shape shape = core.library().shape(sound.id());
            if (shape != null) {
                double[] values = new double[shape.bars().length];
                for (int i = 0; i < values.length; i++) {
                    values[i] = Math.sqrt(shape.bars()[i] / 127.0);
                }
                int color = Look.alpha(Look.sound(core.colorOf(sound.id())), open);
                double progress = playing.stream().filter(one -> one.id().equals(sound.id())).mapToDouble(Mixer.Playing::progress).findFirst().orElse(1);
                paint.wave(cx - 60, cy - 38, 120, 40, values, progress, color, Look.alpha(Look.MUTED, open));
                paint.centered(Face.SMALL, Texts.time(shape.seconds()), cx, cy + 32, soft);
            }
            paint.centered(Face.BOLD, Texts.of(isPlaying(playing, sound.id()) ? "sound.stop" : "sound.play"), cx, cy + 11, text);
            return;
        }
        if (!playing.isEmpty() || core.liveStatus().isOn()) {
            paint.icon(Icon.STOP, cx - 9, cy - 32, text);
            words(paint, "wheel.stop", cx, cy + 14, 2, text);
        } else {
            words(paint, "wheel.help", cx, cy, 3, soft);
        }
        if (pages() > 1) {
            paint.centered(Face.SMALL, (page + 1) + " / " + pages(), cx, cy + 52, soft);
        }
    }

    private static void words(Paint paint, String key, double cx, double cy, int most, int color) {
        List<String> lines = paint.lines(Face.SMALL, Texts.of(key), 138, most);
        double y = cy - lines.size() * 9;
        for (String line : lines) {
            paint.centered(Face.SMALL, line, cx, y, color);
            y += 18;
        }
    }

    public void scroll(double amount) {
        page = Math.floorMod(page + (amount > 0 ? -1 : 1), pages());
    }

    /** The key was released. */
    public void choose(double scale, int width, int height, double mouseX, double mouseY) {
        List<Sound> sounds = shown();
        int slot = slot(mouseX / scale - width / scale / 2, mouseY / scale - height / scale / 2, slots(sounds.size()));
        if (slot >= 0 && slot < sounds.size()) {
            core.toggle(sounds.get(slot).id());
        }
    }

    /** A click in the middle silences everything. Returns whether it was there. */
    public boolean click(double scale, int width, int height, double mouseX, double mouseY) {
        if (Math.hypot(mouseX / scale - width / scale / 2, mouseY / scale - height / scale / 2) < INNER) {
            core.stopAll();
            return true;
        }
        return false;
    }
}
