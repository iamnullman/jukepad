package dev.nullman.jukepad.ui;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;

/** Draws shapes and letters. Sizes are the pixels of a 1080p screen; larger screens get a larger scale. */
public final class Paint {

    private final Device device;
    /** Percent. tools/Assets.java has the same list. */
    private static final int[] SCALES = {100, 125, 150, 200, 250, 300};

    private final int percent;
    private final double scale;
    private final Deque<int[]> clips = new ArrayDeque<>();
    private int originX;
    private int originY;

    /** @param percent one of the scales */
    public Paint(Device device, int percent) {
        this.device = device;
        this.percent = percent;
        this.scale = percent / 100.0;
    }

    /** @param wish what the user asked for, 1 for the usual size */
    public static int scaleFor(int width, int height, double wish) {
        double wanted = Math.max(1, Math.min(width / 1920.0, height / 1080.0)) * wish;
        double room = Math.min(width / 820.0, height / 460.0);
        int found = SCALES[0];
        for (int candidate : SCALES) {
            if (candidate / 100.0 <= Math.min(wanted + 0.08, room)) {
                found = candidate;
            }
        }
        return found;
    }

    public double scale() {
        return scale;
    }

    /** Moves everything drawn from now on; in screen pixels. */
    public void origin(int x, int y) {
        originX = x;
        originY = y;
    }

    private int x(double units) {
        return originX + (int) Math.round(units * scale);
    }

    private int y(double units) {
        return originY + (int) Math.round(units * scale);
    }

    // -- clipping, done here so that edges are exact --

    void clip(double x, double y, double w, double h) {
        int[] next = {x(x), y(y), x(x + w), y(y + h)};
        int[] outer = clips.peek();
        if (outer != null) {
            next = new int[]{Math.max(next[0], outer[0]), Math.max(next[1], outer[1]), Math.min(next[2], outer[2]), Math.min(next[3], outer[3])};
        }
        clips.push(next);
    }

    void unclip() {
        clips.pop();
    }

    private void part(Device.Parts parts, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1) {
        int[] clip = clips.peek();
        if (clip != null) {
            float left = Math.max(x0, clip[0]);
            float top = Math.max(y0, clip[1]);
            float right = Math.min(x1, clip[2]);
            float bottom = Math.min(y1, clip[3]);
            if (right <= left || bottom <= top) {
                return;
            }
            float du = (u1 - u0) / (x1 - x0);
            float dv = (v1 - v0) / (y1 - y0);
            parts.add(left, top, right, bottom, u0 + (left - x0) * du, v0 + (top - y0) * dv, u1 - (x1 - right) * du, v1 - (y1 - bottom) * dv);
        } else if (x1 > x0 && y1 > y0) {
            parts.add(x0, y0, x1, y1, u0, v0, u1, v1);
        }
    }

    private static void solid(Paint paint, Device.Parts parts, float x0, float y0, float x1, float y1) {
        paint.part(parts, x0, y0, x1, y1, 0.5f, 0.5f, 0.5f, 0.5f);
    }

    private void submit(String picture, Supplier<Device.Mask> maker, Device.Parts parts, int color) {
        if (parts.size() > 0 && color >>> 24 != 0) {
            device.draw(picture, maker, parts, color);
        }
    }

    // -- shapes --

    void rect(double x, double y, double w, double h, int color) {
        Device.Parts parts = new Device.Parts();
        solid(this, parts, x(x), y(y), x(x + w), y(y + h));
        submit("disc_8", () -> disc(8, 0), parts, color);
    }

    void round(double x, double y, double w, double h, double radius, int color) {
        int x0 = x(x);
        int y0 = y(y);
        int x1 = x(x + w);
        int y1 = y(y + h);
        int r = Math.min((int) Math.round(radius * scale), Math.min(x1 - x0, y1 - y0) / 2);
        if (r <= 1) {
            rect(x, y, w, h, color);
            return;
        }
        Device.Parts parts = new Device.Parts();
        solid(this, parts, x0 + r, y0, x1 - r, y1);
        solid(this, parts, x0, y0 + r, x0 + r, y1 - r);
        solid(this, parts, x1 - r, y0 + r, x1, y1 - r);
        corners(parts, x0, y0, x1, y1, r);
        submit("disc_" + r, () -> disc(r, 0), parts, color);
    }

    /** A thin line around a rounded shape. */
    void outline(double x, double y, double w, double h, double radius, int color) {
        int x0 = x(x);
        int y0 = y(y);
        int x1 = x(x + w);
        int y1 = y(y + h);
        int r = Math.max(1, Math.min((int) Math.round(radius * scale), Math.min(x1 - x0, y1 - y0) / 2));
        int line = Math.max(1, (int) scale);
        float rim = 0.5f / (2 * r);
        Device.Parts parts = new Device.Parts();
        part(parts, x0 + r, y0, x1 - r, y0 + line, 0.5f, rim, 0.5f, rim);
        part(parts, x0 + r, y1 - line, x1 - r, y1, 0.5f, rim, 0.5f, rim);
        part(parts, x0, y0 + r, x0 + line, y1 - r, 0.5f, rim, 0.5f, rim);
        part(parts, x1 - line, y0 + r, x1, y1 - r, 0.5f, rim, 0.5f, rim);
        corners(parts, x0, y0, x1, y1, r);
        submit("rim_" + r + "_" + line, () -> disc(r, line), parts, color);
    }

    private void corners(Device.Parts parts, int x0, int y0, int x1, int y1, int r) {
        part(parts, x0, y0, x0 + r, y0 + r, 0, 0, 0.5f, 0.5f);
        part(parts, x1 - r, y0, x1, y0 + r, 0.5f, 0, 1, 0.5f);
        part(parts, x0, y1 - r, x0 + r, y1, 0, 0.5f, 0.5f, 1);
        part(parts, x1 - r, y1 - r, x1, y1, 0.5f, 0.5f, 1, 1);
    }

    /** A disc, or only its rim when the line is above 0. */
    private static Device.Mask disc(int radius, int line) {
        int size = radius * 2;
        int[] pixels = new int[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double distance = Math.hypot(x + 0.5 - radius, y + 0.5 - radius);
                double cover = Math.clamp(radius - distance + 0.5, 0, 1);
                if (line > 0) {
                    cover -= Math.clamp(radius - line - distance + 0.5, 0, 1);
                }
                pixels[y * size + x] = (int) Math.round(cover * 255) << 24 | 0xFFFFFF;
            }
        }
        return new Device.Mask(size, size, pixels);
    }

    /** A piece of a ring. Angles in degrees, clockwise from the top; the piece is centred on the angle. */
    void sector(double cx, double cy, double inner, double outer, double angle, double span, double gap, int color) {
        int in = (int) Math.round(inner * scale);
        int out = (int) Math.round(outer * scale);
        double space = gap * scale;
        double middle = Math.toRadians(angle);
        double half = Math.toRadians(span) / 2;
        int[] box = box(in, out, middle, half);
        int px = x(cx);
        int py = y(cy);
        Device.Parts parts = new Device.Parts();
        parts.add(px + box[0], py + box[1], px + box[2], py + box[3], 0, 0, 1, 1);
        submit("ring_" + in + "_" + out + "_" + Math.round(angle * 10) + "_" + Math.round(span * 10) + "_" + Math.round(space),
                () -> ring(in, out, middle, half, space, box), parts, color);
    }

    /** The smallest rectangle around the piece, from its centre. */
    private static int[] box(int inner, int outer, double middle, double half) {
        if (half > Math.PI / 2) {
            return new int[]{-outer, -outer, outer, outer};
        }
        double[] box = {outer, outer, -outer, -outer};
        for (int i = 0; i <= 32; i++) {
            double angle = middle - half + half * 2 * i / 32;
            for (int radius : new int[]{inner, outer}) {
                box[0] = Math.min(box[0], Math.sin(angle) * radius);
                box[1] = Math.min(box[1], -Math.cos(angle) * radius);
                box[2] = Math.max(box[2], Math.sin(angle) * radius);
                box[3] = Math.max(box[3], -Math.cos(angle) * radius);
            }
        }
        int spare = 2 + outer / 400;
        return new int[]{(int) Math.floor(box[0]) - spare, (int) Math.floor(box[1]) - spare, (int) Math.ceil(box[2]) + spare, (int) Math.ceil(box[3]) + spare};
    }

    private static Device.Mask ring(int inner, int outer, double middle, double half, double gap, int[] box) {
        int width = box[2] - box[0];
        int height = box[3] - box[1];
        int[] pixels = new int[width * height];
        boolean whole = half > Math.PI / 2;
        double fromX = Math.cos(middle - half);
        double fromY = Math.sin(middle - half);
        double toX = Math.cos(middle + half);
        double toY = Math.sin(middle + half);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double dx = x + box[0] + 0.5;
                double dy = y + box[1] + 0.5;
                double distance = Math.sqrt(dx * dx + dy * dy);
                double cover = Math.clamp(outer - distance + 0.5, 0, 1);
                if (inner > 0) {
                    cover *= Math.clamp(distance - inner + 0.5, 0, 1);
                }
                if (!whole && cover > 0) {
                    // Distances to both edges, so the gap is equally wide everywhere.
                    double edge = Math.min(dx * fromX + dy * fromY, -dx * toX - dy * toY);
                    cover *= Math.clamp(edge - gap / 2 + 0.5, 0, 1);
                }
                pixels[y * width + x] = (int) Math.round(cover * 255) << 24 | 0xFFFFFF;
            }
        }
        return new Device.Mask(width, height, pixels);
    }

    /** The outline of a sound. @param values from 0 to 1 @param progress how much of it is in the first colour */
    void wave(double x, double y, double w, double h, double[] values, double progress, int played, int rest) {
        int bar = Math.max(1, (int) Math.round(scale * 2));
        int step = bar + Math.max(1, (int) Math.round(scale * 2));
        int count = Math.max(1, (x(x + w) - x(x)) / step);
        float middle = y(y + h / 2);
        double half = h * scale / 2;
        Device.Parts first = new Device.Parts();
        Device.Parts second = new Device.Parts();
        for (int i = 0; i < count; i++) {
            double loudest = 0;
            if (count > values.length) {
                double at = (double) i * (values.length - 1) / Math.max(1, count - 1);
                int before = (int) at;
                int after = Math.min(before + 1, values.length - 1);
                loudest = values[before] + (values[after] - values[before]) * (at - before);
            } else {
                for (int v = i * values.length / count; v < (i + 1) * values.length / count; v++) {
                    loudest = Math.max(loudest, values[v]);
                }
            }
            float tall = (float) Math.max(scale, Math.round(half * Math.clamp(loudest, 0, 1)));
            int left = x(x) + i * step;
            solid(this, (i + 0.5) / count <= progress ? first : second, left, middle - tall, left + bar, middle + tall);
        }
        submit("disc_8", () -> disc(8, 0), first, played);
        submit("disc_8", () -> disc(8, 0), second, rest);
    }

    // -- letters --

    private double advance(Face face, int code) {
        int[] glyph = face.sheet(percent).glyphs.get(code);
        return glyph != null ? glyph[0] / 100.0 : device.otherWidth(Character.toString(code), otherHeight(face));
    }

    private int otherHeight(Face face) {
        return (int) Math.round(face.size * scale);
    }

    double width(Face face, String text) {
        return text.codePoints().mapToDouble(code -> advance(face, code)).sum() / scale;
    }

    /** As much of the start as fits. */
    String start(Face face, String text, double width) {
        double room = width * scale;
        int at = 0;
        while (at < text.length()) {
            int code = text.codePointAt(at);
            room -= advance(face, code);
            if (room < 0) {
                break;
            }
            at += Character.charCount(code);
        }
        return text.substring(0, at);
    }

    String fit(Face face, String text, double width) {
        if (width(face, text) <= width) {
            return text;
        }
        return start(face, text, width - width(face, "…")).stripTrailing() + "…";
    }

    /** Breaks at spaces. The last line is cut when there are more than allowed. */
    List<String> lines(Face face, String text, double width, int most) {
        List<String> out = new ArrayList<>();
        String rest = text.strip();
        while (!rest.isEmpty() && out.size() < most) {
            if (out.size() == most - 1) {
                out.add(fit(face, rest, width));
                break;
            }
            String line = start(face, rest, width);
            if (line.length() < rest.length() && rest.charAt(line.length()) != ' ' && line.lastIndexOf(' ') > 0) {
                line = line.substring(0, line.lastIndexOf(' '));
            }
            if (line.isEmpty()) {
                break;
            }
            out.add(line.strip());
            rest = rest.substring(line.length()).strip();
        }
        return out;
    }

    /** @param y the top of the line; capital letters stand in its middle */
    void text(Face face, String text, double x, double y, int color) {
        Face.Sheet sheet = face.sheet(percent);
        double pen = originX + x * scale;
        double middle = originY + (y + face.line / 2.0) * scale;
        int cell = (int) Math.round(middle + sheet.capital / 2) - sheet.rise;
        float side = sheet.side;
        Device.Parts parts = new Device.Parts();
        for (int i = 0; i < text.length(); ) {
            int code = text.codePointAt(i);
            i += Character.charCount(code);
            int[] glyph = sheet.glyphs.get(code);
            if (glyph == null) {
                pen += other(Character.toString(code), otherHeight(face), pen, middle, color);
                continue;
            }
            int place = (int) Math.round(pen * sheet.places);
            int at = 1 + Math.floorMod(place, sheet.places) * 4;
            int left = Math.floorDiv(place, sheet.places) + glyph[at + 3];
            int width = glyph[at + 2];
            if (width > 0) {
                part(parts, left, cell, left + width, cell + sheet.height, glyph[at] / side, glyph[at + 1] / side,
                        (glyph[at] + width) / side, (glyph[at + 1] + sheet.height) / side);
            }
            pen += glyph[0] / 100.0;
        }
        submit(sheet.picture, null, parts, color);
    }

    private int other(String letter, int height, double x, double middle, int color) {
        int[] clip = clips.peek();
        int left = (int) Math.round(x);
        int top = (int) Math.round(middle - height / 2.0);
        int width = device.otherWidth(letter, height);
        if (clip == null || left >= clip[0] && left + width <= clip[2] && top >= clip[1] && top + height <= clip[3]) {
            device.otherText(letter, left, top, height, color);
        }
        return width;
    }

    void right(Face face, String text, double right, double y, int color) {
        text(face, text, right - width(face, text), y, color);
    }

    void centered(Face face, String text, double center, double y, int color) {
        text(face, text, center - width(face, text) / 2, y, color);
    }

    void icon(Icon icon, double x, double y, int color) {
        text(Face.ICONS, icon.letter, Math.round(x * scale) / scale, y, color);
    }

    /** The small version. */
    void mark(Icon icon, double x, double y, int color) {
        text(Face.MARKS, icon.letter, Math.round(x * scale) / scale, y, color);
    }
}
