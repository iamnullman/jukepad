package dev.nullman.jukepad.ui;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import javax.imageio.ImageIO;

/** Draws the menu into a picture the way the game would, from the same letters and shapes. */
final class ImageDevice implements Device {

    private static final Map<String, Mask> PICTURES = new HashMap<>();

    final BufferedImage image;

    ImageDevice(int width, int height) {
        image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                // Something like a blurred view over a meadow.
                double t = (double) y / height;
                int wave = (int) (12 * Math.sin(x * 0.004) + 8 * Math.sin(y * 0.01 + x * 0.002));
                double ground = Math.clamp((t - 0.36) / 0.18, 0, 1);
                int color = Look.mix(0xFF5C86A8, 0xFF4C6B39, ground * ground * (3 - 2 * ground));
                image.setRGB(x, y, shade(color, wave - (int) (40 * Math.abs(t - 0.45)) - 30));
            }
        }
    }

    private static int shade(int color, int by) {
        int out = 0;
        for (int shift = 0; shift < 24; shift += 8) {
            out |= Math.clamp((color >> shift & 0xFF) + by, 0, 255) << shift;
        }
        return out;
    }

    private static Mask load(String name) {
        try (InputStream in = ImageDevice.class.getResourceAsStream("/assets/jukepad/" + name + ".png")) {
            BufferedImage png = ImageIO.read(Objects.requireNonNull(in, name));
            return new Mask(png.getWidth(), png.getHeight(), png.getRGB(0, 0, png.getWidth(), png.getHeight(), null, 0, png.getWidth()));
        } catch (java.io.IOException exception) {
            throw new java.io.UncheckedIOException(exception);
        }
    }

    @Override
    public void draw(String picture, Supplier<Mask> maker, Parts parts, int color) {
        Mask mask = PICTURES.computeIfAbsent(picture, name -> maker == null ? load(name) : maker.get());
        for (int i = 0; i < parts.size(); i += 8) {
            float[] d = parts.data();
            float x0 = d[i];
            float y0 = d[i + 1];
            float x1 = d[i + 2];
            float y1 = d[i + 3];
            for (int y = Math.max(0, (int) y0); y < Math.min(image.getHeight(), Math.ceil(y1)); y++) {
                for (int x = Math.max(0, (int) x0); x < Math.min(image.getWidth(), Math.ceil(x1)); x++) {
                    double fx = x + 0.5;
                    double fy = y + 0.5;
                    if (fx < x0 || fx >= x1 || fy < y0 || fy >= y1) {
                        continue;
                    }
                    int u = Math.clamp((int) ((d[i + 4] + (fx - x0) / (x1 - x0) * (d[i + 6] - d[i + 4])) * mask.width()), 0, mask.width() - 1);
                    int v = Math.clamp((int) ((d[i + 5] + (fy - y0) / (y1 - y0) * (d[i + 7] - d[i + 5])) * mask.height()), 0, mask.height() - 1);
                    blend(x, y, color, (mask.argb()[v * mask.width() + u] >>> 24) / 255.0);
                }
            }
        }
    }

    private void blend(int x, int y, int color, double cover) {
        double a = (color >>> 24) / 255.0 * cover;
        if (a <= 0) {
            return;
        }
        int back = image.getRGB(x, y);
        int out = 0;
        for (int shift = 0; shift < 24; shift += 8) {
            out |= (int) Math.round((back >> shift & 0xFF) * (1 - a) + (color >> shift & 0xFF) * a) << shift;
        }
        image.setRGB(x, y, out);
    }

    @Override
    public int otherWidth(String character, int height) {
        return height;
    }

    @Override
    public void otherText(String character, int x, int y, int height, int color) {
        for (int i = 1; i < height - 1; i++) {
            for (int[] at : new int[][]{{x + i, y + 1}, {x + i, y + height - 2}, {x + 1, y + i}, {x + height - 2, y + i}}) {
                if (at[0] >= 0 && at[1] >= 0 && at[0] < image.getWidth() && at[1] < image.getHeight()) {
                    blend(at[0], at[1], color, 1);
                }
            }
        }
    }
}
