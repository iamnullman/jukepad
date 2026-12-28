package dev.nullman.jukepad.ui;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import com.google.gson.Gson;

/** The sets of letters made by tools/Assets.java, one picture for each scale, so nothing is ever blurred. */
enum Face {
    SMALL(13, 17), TEXT(15, 20), BOLD(15, 20), TITLE(20, 26), ICONS(18, 18), MARKS(14, 14);

    /** At a scale of 1 in pixels. */
    final int size;
    final int line;
    private final Map<Integer, Sheet> sheets = new HashMap<>();

    Face(int size, int line) {
        this.size = size;
        this.line = line;
    }

    static final class Sheet {
        int side;
        int height;
        /** From the top of a letter's cell to the line it stands on. */
        int rise;
        double capital;
        /** Every letter is there several times, each one moved by a part of a pixel. */
        int places;
        /** By character code: hundredths of the advance, then x, y, width and offset for every place. */
        Map<Integer, int[]> glyphs = new HashMap<>();
        transient String picture;
    }

    /** @param scale in percent */
    Sheet sheet(int scale) {
        return sheets.computeIfAbsent(scale, percent -> {
            String picture = "letters/" + name().toLowerCase(Locale.ROOT) + "_" + percent;
            try (Reader in = new InputStreamReader(
                    Objects.requireNonNull(Face.class.getResourceAsStream("/assets/jukepad/" + picture + ".json"), picture), StandardCharsets.UTF_8)) {
                Sheet sheet = new Gson().fromJson(in, Sheet.class);
                sheet.picture = picture;
                return sheet;
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        });
    }
}
