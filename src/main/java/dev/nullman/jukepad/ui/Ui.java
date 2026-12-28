package dev.nullman.jukepad.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;

/** The controls of the menu. Everything is drawn anew in every frame, and what was drawn is what can be clicked. */
final class Ui {

    public enum Pointer {
        ARROW, HAND, TEXT
    }

    public interface Clipboard {
        String clipboard();

        void clipboard(String text);
    }


    static final double CONTROL = 34;
    static final double CORNER = 8;
    private static final double SWITCH = 34;
    private static final long TIP_AFTER = 350;

    /** A part of the menu that reacts. The last one drawn is on top. */
    static final class Zone {
        final String key;
        final double x;
        final double y;
        final double w;
        final double h;
        final Runnable click;
        /** For the right mouse button. */
        Runnable alternative;
        /** Gets the place inside the zone from 0 to 1. */
        DoubleConsumer drag;
        boolean isText;

        private Zone(String key, double x, double y, double w, double h, Runnable click) {
            this.key = key;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.click = click;
        }

        boolean contains(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    /** A part whose content can be longer than its height. */
    static final class Scroll {
        private double offset;
        private double shown;
        private double content;
        private double height;
        private double x;
        private double y;
        private double w;
        private double[] wish;

        private void limit() {
            offset = Math.clamp(offset, 0, Math.max(0, content - height));
        }

        /** Makes this part visible as soon as the size is known. */
        void show(double from, double to) {
            wish = new double[]{from, to};
        }

        private void grantWish() {
            if (wish != null) {
                offset = Math.min(Math.max(offset, wish[1] - height), wish[0]);
                wish = null;
            }
        }

        void top() {
            offset = 0;
        }
    }

    private record Tip(String text, double x, double y, double w, double h) {
    }

    private Paint paint;
    private double mouseX;
    private double mouseY;
    private long now;
    private double passed;
    private final Map<String, Double> eased = new HashMap<>();
    private List<Zone> zones = new ArrayList<>();
    private List<Zone> drawn = new ArrayList<>();
    private List<Scroll> scrolls = new ArrayList<>();
    private List<Scroll> drawnScrolls = new ArrayList<>();
    private double[] clip;
    private Zone held;
    private TextBox focus;
    private String marked = "";
    private Tip tip;
    private String tipOf = "";
    private long tipSince;

    Paint paint() {
        return paint;
    }

    long now() {
        return now;
    }

    TextBox focus() {
        return focus;
    }

    void focus(TextBox box) {
        focus = box;
    }

    void begin(Paint newPaint, double x, double y) {
        long time = System.currentTimeMillis();
        passed = Math.min(100, time - now) / 1000.0;
        now = time;
        paint = newPaint;
        mouseX = x;
        mouseY = y;
        drawn = new ArrayList<>();
        drawnScrolls = new ArrayList<>();
        clip = null;
        tip = null;
    }

    void end(double width, double height) {
        for (Zone zone : drawn) {
            if (zone.key.equals(marked)) {
                paint.outline(zone.x - 2, zone.y - 2, zone.w + 4, zone.h + 4, 10, Look.TEXT);
            }
        }
        zones = drawn;
        scrolls = drawnScrolls;
        drawTip(width, height);
    }

    // -- input --

    private Optional<Zone> at(double x, double y) {
        return zones.reversed().stream().filter(zone -> zone.contains(x, y)).findFirst();
    }

    void press(double x, double y, boolean alternative) {
        marked = "";
        tipOf = "";
        Optional<Zone> hit = at(x, y);
        if (alternative) {
            hit.map(zone -> zone.alternative).ifPresent(Runnable::run);
            return;
        }
        focus = null;
        hit.ifPresent(zone -> {
            held = zone;
            if (zone.drag != null) {
                zone.drag.accept(Math.clamp((x - zone.x) / zone.w, 0, 1));
            } else {
                zone.click.run();
            }
        });
    }

    void drag(double x) {
        if (held != null && held.drag != null) {
            held.drag.accept(Math.clamp((x - held.x) / held.w, 0, 1));
        }
    }

    void release() {
        held = null;
    }

    void scroll(double x, double y, double amount) {
        for (Scroll scroll : scrolls.reversed()) {
            if (x >= scroll.x && x < scroll.x + scroll.w && y >= scroll.y && y < scroll.y + scroll.height) {
                scroll.offset -= amount * 65;
                scroll.limit();
                return;
            }
        }
    }

    /** Tab walks through everything that can be clicked, Enter uses it. */
    boolean key(int key, boolean shift, Clipboard clipboard, Shortcut shortcut) {
        if (focus != null && key != KeyCodes.TAB) {
            return focus.key(key, shortcut, clipboard);
        }
        Optional<Zone> current = zones.stream().filter(zone -> zone.key.equals(marked)).findFirst();
        switch (key) {
            case KeyCodes.TAB -> {
                focus = null;
                if (!zones.isEmpty()) {
                    int at = current.map(zones::indexOf).orElse(shift ? zones.size() : -1);
                    marked = zones.get(Math.floorMod(at + (shift ? -1 : 1), zones.size())).key;
                }
                return true;
            }
            case KeyCodes.ENTER, KeyCodes.KEYPAD_ENTER, KeyCodes.SPACE -> {
                current.ifPresent(zone -> zone.click.run());
                return current.isPresent();
            }
            default -> {
                return false;
            }
        }
    }

    boolean type(String text) {
        if (focus == null) {
            return false;
        }
        focus.type(text);
        return true;
    }

    /** What the mouse pointer should look like. */
    Pointer pointer() {
        return (held != null ? Optional.of(held) : at(mouseX, mouseY))
                .map(zone -> zone.isText ? Pointer.TEXT : Pointer.HAND).orElse(Pointer.ARROW);
    }

    /** For tests: uses the control with this key as if it was clicked. */
    boolean use(String key, boolean alternative) {
        Optional<Zone> zone = zones.stream().filter(candidate -> candidate.key.equals(key)).findFirst();
        zone.ifPresent(found -> press(found.x + found.w / 2, found.y + found.h / 2, alternative));
        release();
        return zone.isPresent();
    }

    /** The control the Tab key has reached. */
    String marked() {
        return marked;
    }

    void unmark() {
        marked = "";
    }

    List<Zone> zones() {
        return zones;
    }

    // -- building blocks --

    Zone zone(String key, double x, double y, double w, double h, Runnable click) {
        double left = x;
        double top = y;
        double right = x + w;
        double bottom = y + h;
        if (clip != null) {
            left = Math.max(left, clip[0]);
            top = Math.max(top, clip[1]);
            right = Math.min(right, clip[2]);
            bottom = Math.min(bottom, clip[3]);
        }
        Zone zone = new Zone(key, left, top, right - left, bottom - top, click);
        if (right > left && bottom > top) {
            drawn.add(zone);
        }
        return zone;
    }

    boolean isOver(double x, double y, double w, double h) {
        boolean visible = clip == null || mouseX >= clip[0] && mouseX < clip[2] && mouseY >= clip[1] && mouseY < clip[3];
        return visible && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    /** Moves softly towards the wanted value. */
    double ease(String key, double wanted) {
        double value = eased.getOrDefault(key, wanted);
        value += (wanted - value) * Math.min(1, passed * 18);
        if (Math.abs(wanted - value) < 0.01) {
            value = wanted;
        }
        eased.put(key, value);
        return value;
    }

    double hover(String key, double x, double y, double w, double h) {
        return ease("hover " + key, isOver(x, y, w, h) ? 1 : 0);
    }

    /** The bar lies in the last pixels of the width, so the content should end before them. */
    void scroll(Scroll scroll, double x, double y, double w, double h, double content, Consumer<Double> draw) {
        scroll.x = x;
        scroll.y = y;
        scroll.w = w;
        scroll.height = h;
        scroll.content = content;
        scroll.grantWish();
        scroll.limit();
        scroll.shown += (scroll.offset - scroll.shown) * Math.min(1, passed * 20);
        if (Math.abs(scroll.offset - scroll.shown) < 0.5) {
            scroll.shown = scroll.offset;
        }
        drawnScrolls.add(scroll);
        double[] before = clip;
        clip = new double[]{x, y, x + w, y + h};
        paint.clip(x, y, w, h);
        draw.accept(y - scroll.shown);
        paint.unclip();
        clip = before;
        if (content > h + 0.5) {
            double size = Math.max(28, h * h / content);
            double at = (h - size) * scroll.shown / (content - h);
            paint.round(x + w - 4, y + at, 4, size, 2, Look.HOVER);
        }
    }

    // -- tips --

    void tip(String key, String text, double x, double y, double w, double h) {
        if (!isOver(x, y, w, h)) {
            if (tipOf.equals(key)) {
                tipOf = "";
            }
            return;
        }
        if (!tipOf.equals(key)) {
            tipOf = key;
            tipSince = now;
        }
        if (now - tipSince >= TIP_AFTER) {
            tip = new Tip(text, x, y, w, h);
        }
    }

    private void drawTip(double width, double height) {
        if (tip == null) {
            return;
        }
        List<String> lines = paint.lines(Face.SMALL, tip.text, 300, 4);
        double w = lines.stream().mapToDouble(line -> paint.width(Face.SMALL, line)).max().orElse(0) + 20;
        double h = lines.size() * Face.SMALL.line + 13;
        double x = Math.clamp(tip.x + tip.w / 2 - w / 2, 8, Math.max(8, width - w - 8));
        double y = tip.y + tip.h + 7;
        if (y + h > height - 8) {
            y = tip.y - h - 7;
        }
        paint.round(x, y, w, h, 7, Look.HOVER);
        paint.outline(x, y, w, h, 7, Look.LINE);
        for (int i = 0; i < lines.size(); i++) {
            paint.text(Face.SMALL, lines.get(i), x + 10, y + 6 + i * Face.SMALL.line, Look.TEXT);
        }
    }

    // -- controls --

    enum Kind {
        /** The one thing to do here. */
        MAIN,
        QUIET,
        LIVE
    }

    double buttonWidth(String label, Icon icon) {
        return Math.ceil(paint.width(Face.BOLD, label)) + (icon == null ? 28 : 52);
    }

    void button(String key, String label, Icon icon, double x, double y, double w, Kind kind, boolean enabled, Runnable click) {
        double hover = enabled ? hover(key, x, y, w, CONTROL) : 0;
        int back = switch (kind) {
            case MAIN -> Look.mix(Look.TEXT, 0xFFD4D4D8, hover);
            case QUIET -> Look.mix(Look.RAISED, Look.HOVER, hover);
            case LIVE -> Look.mix(Look.LIVE, 0xFFFF7A73, hover);
        };
        double strength = enabled ? 1 : 0.4;
        int front = Look.alpha(kind == Kind.QUIET ? Look.TEXT : Look.PANEL, strength);
        paint.round(x, y, w, CONTROL, CORNER, Look.alpha(back, strength));
        if (kind == Kind.QUIET) {
            paint.outline(x, y, w, CONTROL, CORNER, Look.LINE);
        }
        String shown = paint.fit(Face.BOLD, label, w - (icon == null ? 16 : 40));
        double left = x + (w - paint.width(Face.BOLD, shown) - (icon == null ? 0 : 23)) / 2;
        if (icon != null) {
            paint.mark(icon, left + 1, y + (CONTROL - Face.MARKS.line) / 2, front);
            left += 23;
        }
        paint.text(Face.BOLD, shown, left, y + (CONTROL - Face.BOLD.line) / 2, front);
        if (enabled) {
            zone(key, x, y, w, CONTROL, click);
        }
    }

    void iconButton(String key, Icon icon, double x, double y, String about, boolean on, Runnable click) {
        double hover = hover(key, x, y, CONTROL, CONTROL);
        paint.round(x, y, CONTROL, CONTROL, CORNER, Look.alpha(Look.RAISED, on ? 1 : hover));
        paint.icon(icon, x + (CONTROL - Icon.SIZE) / 2, y + (CONTROL - Icon.SIZE) / 2, Look.mix(Look.SOFT, Look.TEXT, on ? 1 : hover));
        zone(key, x, y, CONTROL, CONTROL, click);
        tip(key, about, x, y, CONTROL, CONTROL);
    }

    /** A small button without a frame, 24 on both sides. */
    void markButton(String key, Icon icon, double x, double y, int color, Runnable click) {
        double hover = hover(key, x, y, 24, 24);
        paint.round(x, y, 24, 24, 6, Look.alpha(color, hover * 0.16));
        paint.mark(icon, x + 5, y + 5, color);
        zone(key, x, y, 24, 24, click);
    }

    /** 18 high. */
    void track(String key, double x, double y, double w, double fraction, DoubleConsumer change) {
        double knob = 6;
        double middle = y + 9;
        double at = x + knob + (w - knob * 2) * Math.clamp(fraction, 0, 1);
        double hover = ease("hover " + key, isOver(x, y, w, 18) || held != null && held.key.equals(key) ? 1 : 0);
        paint.round(x, middle - 2, w, 4, 2, Look.HOVER);
        paint.round(x, middle - 2, at - x, 4, 2, Look.mix(Look.SOFT, Look.TEXT, hover));
        double r = knob + hover;
        paint.round(at - r, middle - r, r * 2, r * 2, r, Look.TEXT);
        zone(key, x, y, w, 18, () -> { }).drag = place -> change.accept(Math.clamp((place * w - knob) / (w - knob * 2), 0, 1));
    }

    /** 44 high. */
    void slider(String key, String label, String value, double x, double y, double w, double fraction, DoubleConsumer change) {
        paint.right(Face.SMALL, value, x + w, y + 1, Look.TEXT);
        paint.text(Face.TEXT, paint.fit(Face.TEXT, label, w - paint.width(Face.SMALL, value) - 12), x, y, Look.SOFT);
        track(key, x, y + 24, w, fraction, change);
    }

    /** 32 high. */
    void toggle(String key, String label, double x, double y, double w, boolean on, Runnable click) {
        double hover = hover(key, x, y, w, 32);
        paint.text(Face.TEXT, paint.fit(Face.TEXT, label, w - SWITCH - 12), x, y + 6, Look.mix(Look.SOFT, Look.TEXT, hover));
        double state = ease("switch " + key, on ? 1 : 0);
        double left = x + w - SWITCH;
        paint.round(left, y + 6, SWITCH, 20, 10, Look.mix(Look.HOVER, Look.TEXT, state));
        paint.round(left + 3 + (SWITCH - 20) * state, y + 9, 14, 14, 7, Look.mix(Look.SOFT, Look.PANEL, state));
        zone(key, x, y, w, 32, click);
    }

    /** Several choices in one frame. Without room only the chosen one shows its name. */
    double segments(String key, String[] labels, Icon[] icons, double x, double y, double w, int chosen, IntConsumer choose) {
        double[] wide = new double[labels.length];
        double all = 0;
        for (int i = 0; i < labels.length; i++) {
            boolean named = icons == null || w != 0 || i == chosen;
            wide[i] = (named ? Math.ceil(paint.width(Face.TEXT, labels[i])) + 24 : 14) + (icons == null ? 0 : named ? 20 : 18);
            all += wide[i];
        }
        double total = w > 0 ? w : all + 6;
        double spare = (total - 6 - all) / labels.length;
        paint.round(x, y, total, CONTROL, CORNER, Look.PAD);
        paint.outline(x, y, total, CONTROL, CORNER, Look.LINE);
        double at = x + 3;
        for (int i = 0; i < labels.length; i++) {
            int number = i;
            double width = wide[i] + spare;
            boolean on = i == chosen;
            double hover = hover(key + " " + i, at, y, width, CONTROL);
            if (on) {
                paint.round(at, y + 3, width, CONTROL - 6, 6, Look.HOVER);
            }
            int color = Look.mix(Look.SOFT, Look.TEXT, on ? 1 : hover);
            boolean named = icons == null || w != 0 || on;
            String label = named ? paint.fit(Face.TEXT, labels[i], width - (icons == null ? 8 : 34)) : "";
            double left = at + (width - paint.width(Face.TEXT, label) - (icons == null ? 0 : named ? 21 : 14)) / 2;
            if (icons != null) {
                paint.mark(icons[i], left, y + (CONTROL - Face.MARKS.line) / 2, color);
                left += 21;
            }
            paint.text(Face.TEXT, label, left, y + (CONTROL - Face.TEXT.line) / 2, color);
            zone(key + " " + i, at, y, width, CONTROL, () -> choose.accept(number));
            at += width;
        }
        return total;
    }

    /** Several lines of quiet text. @return their height */
    double note(String text, double x, double y, double w, int most) {
        double at = y;
        for (String line : paint.lines(Face.SMALL, text, w, most)) {
            paint.text(Face.SMALL, line, x, at, Look.MUTED);
            at += Face.SMALL.line + 1;
        }
        return at - y;
    }
}
