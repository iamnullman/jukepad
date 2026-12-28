import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/**
 * Draws the letters and icons of the menu for every scale, and the logo. Not part of the build:
 *   java tools/Assets.java <Geist-Regular.ttf> <Geist-SemiBold.ttf> <lucide.ttf> <lucide.css>
 */
public class Assets {
    /** Percent. Paint.java has the same list. */
    static final int[] SCALES = {100, 125, 150, 200, 250, 300};
    /** Name in the code, name in Lucide. The order gives the character codes from U+E000 on; Icon.java has the same order. */
    static final String[] ICONS = {"play", "square", "star", "search", "download", "folder-open", "settings-2", "x", "music", "globe", "monitor",
            "radio", "triangle-alert", "mic-off", "sliders-horizontal", "trash-2", "check", "headphones", "users", "keyboard", "repeat"};
    static final List<String> FILLED = List.of("play", "square", "star");
    static final Path OUT = Path.of("src/main/resources/assets/jukepad");
    static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);

    record Drawing(Shape shape, int left, int width, int[] at) {
    }

    /** @param drawings the same letter, each one moved a little further to the right */
    record Cell(int code, double advance, List<Drawing> drawings) {
    }

    public static void main(String[] args) throws Exception {
        Font regular = Font.createFont(Font.TRUETYPE_FONT, new File(args[0]));
        Font semibold = Font.createFont(Font.TRUETYPE_FONT, new File(args[1]));
        Font lucide = Font.createFont(Font.TRUETYPE_FONT, new File(args[2]));
        String css = Files.readString(Path.of(args[3]));

        List<Integer> letters = new ArrayList<>();
        for (int[] range : new int[][]{{0x20, 0x7e}, {0xa0, 0x17f}, {0x2010, 0x2026}, {0x2039, 0x203a}}) {
            for (int c = range[0]; c <= range[1]; c++) letters.add(c);
        }
        for (int scale : SCALES) {
            letters("small", regular, 13, scale, letters);
            letters("text", regular, 15, scale, letters);
            letters("bold", semibold, 15, scale, letters);
            letters("title", semibold, 20, scale, letters);
            icons("icons", lucide, css, 18, scale);
            icons("marks", lucide, css, 14, scale);
        }
        logo();
    }

    static void letters(String name, Font font, int size, int scale, List<Integer> codes) throws Exception {
        float em = size * scale / 100f;
        Font sized = font.deriveFont(em);
        int rise = (int) Math.ceil(em * 1.05);
        int height = rise + (int) Math.ceil(em * 0.32);
        // Small letters need places between the pixels, or their spacing looks uneven.
        int places = name.equals("title") ? 1 : scale < 200 ? 4 : 2;
        List<Cell> cells = new ArrayList<>();
        for (int code : codes) {
            if (!font.canDisplay(code)) continue;
            var glyph = sized.createGlyphVector(CONTEXT, Character.toString(code));
            cells.add(cell(code, glyph.getOutline(), glyph.getGlyphMetrics(0).getAdvanceX(), places));
        }
        double capital = sized.createGlyphVector(CONTEXT, "H").getOutline().getBounds2D().getHeight();
        write(name + "_" + scale, cells, rise, height, capital, places);
    }

    static void icons(String name, Font font, String css, int size, int scale) throws Exception {
        int em = Math.round(size * scale / 100f);
        Font sized = font.deriveFont((float) em);
        List<Cell> cells = new ArrayList<>();
        // The square sits in the middle of the grid all icons share.
        Rectangle2D frame = outline(sized, css, "square").getBounds2D();
        for (int i = 0; i < ICONS.length; i++) {
            Shape shape = AffineTransform.getTranslateInstance(em / 2.0 - frame.getCenterX(), -em / 2.0 - frame.getCenterY())
                    .createTransformedShape(outline(sized, css, ICONS[i]));
            cells.add(cell(0xE000 + i, FILLED.contains(ICONS[i]) ? filled(shape) : shape, em, 1));
        }
        write(name + "_" + scale, cells, em, em, em, 1);
    }

    /** Keeps only the outer line of a stroked icon, so its inside is solid. */
    static Shape filled(Shape shape) {
        Area area = new Area();
        Path2D part = new Path2D.Double();
        double[] c = new double[6];
        for (var it = shape.getPathIterator(null); !it.isDone(); it.next()) {
            switch (it.currentSegment(c)) {
                case 0 -> {
                    part = new Path2D.Double();
                    part.moveTo(c[0], c[1]);
                }
                case 1 -> part.lineTo(c[0], c[1]);
                case 2 -> part.quadTo(c[0], c[1], c[2], c[3]);
                case 3 -> part.curveTo(c[0], c[1], c[2], c[3], c[4], c[5]);
                default -> {
                    part.closePath();
                    area.add(new Area(part));
                }
            }
        }
        return area;
    }

    static Shape outline(Font font, String css, String icon) {
        Matcher m = Pattern.compile("\\.icon-" + Pattern.quote(icon) + "::?before *\\{ *content: *\"\\\\([0-9a-f]+)\"").matcher(css);
        if (!m.find()) throw new IllegalArgumentException("No icon " + icon);
        return font.createGlyphVector(CONTEXT, Character.toString(Integer.parseInt(m.group(1), 16))).getOutline();
    }

    static Cell cell(int code, Shape shape, double advance, int places) {
        List<Drawing> drawings = new ArrayList<>();
        for (int i = 0; i < places; i++) {
            Shape moved = AffineTransform.getTranslateInstance((double) i / places, 0).createTransformedShape(shape);
            Rectangle2D box = moved.getBounds2D();
            int left = box.isEmpty() ? 0 : (int) Math.floor(box.getMinX());
            int width = box.isEmpty() ? 0 : (int) Math.ceil(box.getMaxX()) - left;
            drawings.add(new Drawing(moved, left, width, new int[2]));
        }
        return new Cell(code, advance, drawings);
    }

    static void write(String name, List<Cell> cells, int rise, int height, double capital, int places) throws Exception {
        List<Drawing> all = cells.stream().flatMap(c -> c.drawings.stream()).toList();
        int side = 64;
        while (!place(all, side, height)) side *= 2;
        BufferedImage image = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(Color.WHITE);
        StringJoiner glyphs = new StringJoiner(",");
        for (Cell c : cells) {
            StringJoiner numbers = new StringJoiner(",", "\"" + c.code + "\":[", "]").add(Long.toString(Math.round(c.advance * 100)));
            for (Drawing d : c.drawings) {
                g.fill(AffineTransform.getTranslateInstance(d.at[0] - d.left, d.at[1] + rise).createTransformedShape(d.shape));
                numbers.add(d.at[0] + "," + d.at[1] + "," + d.width + "," + d.left);
            }
            glyphs.add(numbers.toString());
        }
        Files.createDirectories(OUT.resolve("letters"));
        ImageIO.write(image, "png", OUT.resolve("letters/" + name + ".png").toFile());
        Files.writeString(OUT.resolve("letters/" + name + ".json"), "{\"side\":" + side + ",\"height\":" + height + ",\"rise\":" + rise
                + ",\"capital\":" + Math.round(capital * 100) / 100.0 + ",\"places\":" + places + ",\"glyphs\":{" + glyphs + "}}");
    }

    static boolean place(List<Drawing> all, int side, int height) {
        int x = 1;
        int y = 1;
        for (Drawing d : all) {
            if (x + d.width + 1 > side) {
                x = 1;
                y += height + 1;
            }
            d.at[0] = x;
            d.at[1] = y;
            x += d.width + 1;
        }
        return y + height + 1 <= side;
    }

    /** A pad grid that shows a note. Logo.java draws the same one in the menu. */
    static void logo() throws Exception {
        String[] rows = {".aaaa", ".a..b", ".a..b", "cc.bb", "cc.bb"};
        int s = 512;
        BufferedImage image = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x0C0C0E));
        g.fillRoundRect(0, 0, s, s, 128, 128);
        int size = 68;
        int step = 82;
        int start = (s - step * 4 - size) / 2;
        for (int y = 0; y < 5; y++) {
            for (int x = 0; x < 5; x++) {
                g.setColor(new Color(switch (rows[y].charAt(x)) {
                    case 'a' -> 0xFF8A65;
                    case 'b' -> 0xF2C14B;
                    case 'c' -> 0x5CC8F2;
                    default -> 0x222226;
                }));
                g.fillRoundRect(start + x * step, start + y * step, size, size, 26, 26);
            }
        }
        ImageIO.write(image, "png", OUT.resolve("icon.png").toFile());
    }
}
