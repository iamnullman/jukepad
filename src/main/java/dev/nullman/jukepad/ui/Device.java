package dev.nullman.jukepad.ui;

import java.util.function.Supplier;

/** The few drawing steps that differ between the game and a picture made by a test. All sizes are screen pixels. */
public interface Device {

    /** A white picture whose opacity is the shape. */
    record Mask(int width, int height, int[] argb) {
    }

    /** Parts of a picture in one colour. Eight numbers each: left, top, right, bottom, and the same in the picture from 0 to 1. */
    final class Parts {
        float[] data = new float[64];
        int size;

        void add(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1) {
            if (size + 8 > data.length) {
                data = java.util.Arrays.copyOf(data, size * 2);
            }
            float[] part = {x0, y0, x1, y1, u0, v0, u1, v1};
            System.arraycopy(part, 0, data, size, 8);
            size += 8;
        }

        public float[] data() {
            return data;
        }

        public int size() {
            return size;
        }
    }

    /** @param maker draws the picture on first use, or null when it is one of the files of the mod */
    void draw(String picture, Supplier<Mask> maker, Parts parts, int color);

    /** For characters the own letters do not cover, such as Japanese song titles. */
    int otherWidth(String character, int height);

    void otherText(String character, int x, int y, int height, int color);
}
