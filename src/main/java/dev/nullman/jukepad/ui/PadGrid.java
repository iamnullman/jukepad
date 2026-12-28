package dev.nullman.jukepad.ui;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.nullman.jukepad.Core;
import dev.nullman.jukepad.audio.Mixer;
import dev.nullman.jukepad.audio.Shape;
import dev.nullman.jukepad.config.Settings.SoundSettings;
import dev.nullman.jukepad.download.Download;
import dev.nullman.jukepad.download.Downloads;
import dev.nullman.jukepad.library.Sound;

/** One pad for every sound. A click plays it, the right button opens its settings. */
final class PadGrid {

    private static final double HEIGHT = 124;
    private static final double LEAST_WIDTH = 196;
    private static final double GAP = 10;
    private static final double CORNER = 10;
    private static final double INSET = 14;
    private static final double BAR = 14;

    private final Panel panel;
    private final Core core;
    private final TextBox search = new TextBox(500);
    private final Ui.Scroll scroll = new Ui.Scroll();
    private final Map<String, double[]> waves = new HashMap<>();
    private final Map<String, Shape> waveOf = new HashMap<>();
    private int columns = 1;
    private boolean refused;
    /** The pad the arrow keys have reached. */
    private String current = "";
    private boolean reveal;

    PadGrid(Panel panel) {
        this.panel = panel;
        this.core = panel.core;
        search.onChange(() -> {
            refused = false;
            scroll.top();
        });
        search.onEnter(this::submit);
    }

    // -- the box at the top: finds sounds, and downloads what is not there --

    void drawSearch(Ui ui, double x, double y, double w) {
        Paint paint = ui.paint();
        String typed = search.text().strip();
        boolean link = Downloads.isLink(typed);
        String label = Texts.of("download.start");
        double wide = link ? ui.buttonWidth(label, Icon.DOWNLOAD) - 8 : typed.isEmpty() ? 0 : 28;
        search.draw(ui, "search", Texts.of("search.hint"), x, y, w, 40, Face.TEXT, link ? Icon.DOWNLOAD : Icon.SEARCH, wide);
        if (link) {
            double hover = ui.hover("download", x + w - wide - 4, y + 4, wide, 32);
            paint.round(x + w - wide - 4, y + 4, wide, 32, 6, Look.mix(Look.TEXT, 0xFFD4D4D8, hover));
            paint.centered(Face.BOLD, label, x + w - wide / 2 - 4, y + 10, Look.PANEL);
            ui.zone("download", x + w - wide - 4, y + 4, wide, 32, this::download);
        } else if (!typed.isEmpty()) {
            ui.markButton("search_clear", Icon.CLOSE, x + w - 32, y + 8, Look.SOFT, this::clear);
        }
    }

    void startSearch(Ui ui) {
        search.selectAll();
        ui.focus(search);
    }

    boolean isSearching() {
        return !search.text().isEmpty() || panel.ui.focus() == search;
    }

    void clear() {
        search.set("");
        refused = false;
        scroll.top();
    }

    private void submit() {
        List<Sound> found = visible();
        if (search.text().isBlank()) {
            return;
        }
        if (found.isEmpty()) {
            download();
        } else {
            current = found.getFirst().id();
            reveal = true;
            panel.ui.focus(null);
        }
    }

    private void download() {
        refused = !core.downloads().add(search.text());
        if (!refused) {
            search.set("");
            scroll.top();
            panel.ui.focus(null);
        }
    }

    // -- pads --

    private static String plain(String text) {
        return Normalizer.normalize(text.toLowerCase(Locale.of("tr")).replace('ı', 'i'), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    private List<Sound> visible() {
        String wanted = plain(search.text().strip());
        return core.library().sounds().stream().filter(sound -> plain(core.nameOf(sound)).contains(wanted)).toList();
    }

    /** The outline of a sound, or a flat line while it is not known. */
    double[] wave(String id) {
        Shape shape = core.library().shape(id);
        if (shape == null) {
            return new double[]{0};
        }
        if (waveOf.get(id) != shape) {
            double[] values = new double[shape.bars().length];
            for (int i = 0; i < values.length; i++) {
                values[i] = Math.pow(shape.bars()[i] / 127.0, 0.8);
            }
            waveOf.put(id, shape);
            waves.put(id, values);
        }
        return waves.get(id);
    }

    void show(String id) {
        current = id;
        reveal = true;
    }

    void draw(Ui ui, double x, double y, double w, double h) {
        List<Sound> sounds = visible();
        String typed = search.text().strip();
        // A finished download has its own pad as soon as the folder was read again.
        List<Download> downloads = typed.isEmpty() ? core.downloads().list().stream()
                .filter(one -> one.step() != Download.Step.DONE || core.library().find(one.sound()).isEmpty()).toList() : List.of();
        if (sounds.isEmpty() && downloads.isEmpty() && typed.isEmpty()) {
            if (core.library().isScanned()) {
                drawEmpty(ui, x, y, w, h);
            }
            return;
        }
        columns = Math.max(1, (int) ((w + GAP) / (LEAST_WIDTH + GAP)));
        double wide = (w - (columns - 1) * GAP) / columns;
        double row = HEIGHT + GAP;
        int before = downloads.size();
        int count = before + sounds.size() + (typed.isEmpty() ? 0 : 1);
        if (reveal) {
            reveal = false;
            int at = sounds.stream().map(Sound::id).toList().indexOf(current);
            if (at >= 0) {
                double top = (double) ((before + at) / columns) * row;
                scroll.show(top, top + row);
            }
        }
        Map<String, Mixer.Playing> playing = new HashMap<>();
        core.mixer().playing().forEach(now -> playing.put(now.id(), now));
        ui.scroll(scroll, x, y, w + BAR, h, Math.ceilDiv(count, columns) * row + GAP, start -> {
            for (int i = 0; i < count; i++) {
                double left = x + i % columns * (wide + GAP);
                double top = start + GAP + (double) (i / columns) * row;
                if (top > y + h || top + HEIGHT < y) {
                    continue;
                }
                if (i < before) {
                    drawDownload(ui, downloads.get(i), i, left, top, wide);
                } else if (i < before + sounds.size()) {
                    Sound sound = sounds.get(i - before);
                    drawPad(ui, sound, playing.get(sound.id()), left, top, wide);
                } else {
                    drawOffer(ui, typed, left, top, wide);
                }
            }
        });
    }

    private void drawEmpty(Ui ui, double x, double y, double w, double h) {
        Paint paint = ui.paint();
        double top = y + h / 2 - 70;
        paint.centered(Face.TITLE, Texts.of("empty"), x + w / 2, top, Look.TEXT);
        double at = top + 36;
        for (String line : paint.lines(Face.TEXT, Texts.of("empty.about"), Math.min(w, 460), 3)) {
            paint.centered(Face.TEXT, line, x + w / 2, at, Look.SOFT);
            at += 22;
        }
        String label = Texts.of("open_folder");
        double wide = ui.buttonWidth(label, Icon.FOLDER);
        ui.button("empty_folder", label, Icon.FOLDER, x + (w - wide) / 2, at + 14, wide, Ui.Kind.QUIET, true,
                () -> panel.host.open(core.library().folder()));
    }

    private void drawPad(Ui ui, Sound sound, Mixer.Playing playing, double x, double y, double w) {
        Paint paint = ui.paint();
        String id = sound.id();
        String key = "pad " + id;
        int color = Look.sound(core.colorOf(id));
        double hover = ui.hover(key, x, y, w, HEIGHT);
        Ui.Zone zone = ui.zone(key, x, y, w, HEIGHT, () -> {
            current = "";
            core.toggle(id);
        });
        zone.alternative = () -> panel.openSound(id);

        if (playing == null) {
            paint.round(x, y, w, HEIGHT, CORNER, Look.mix(Look.PAD, Look.RAISED, hover));
            drawContent(paint, sound, x, y, w, Look.TEXT, Look.mix(Look.PAD, color, 0.62 + hover * 0.38), Look.MUTED, Look.HOVER, "");
        } else {
            // The colour runs through the pad as the sound plays, and the writing turns dark where it has been.
            double done = w * playing.progress();
            Shape shape = core.library().shape(id);
            String time = shape == null || playing.length() == 0 ? "" : Texts.time(shape.seconds() * (1 - playing.progress()));
            int dim = Look.mix(Look.PAD, color, 0.2 + hover * 0.06);
            paint.clip(x + done, y, w - done, HEIGHT);
            paint.round(x, y, w, HEIGHT, CORNER, dim);
            drawContent(paint, sound, x, y, w, Look.TEXT, Look.mix(dim, color, 0.75), Look.mix(dim, Look.TEXT, 0.7), Look.mix(dim, color, 0.25), time);
            paint.unclip();
            int lit = Look.mix(color, 0xFFFFFFFF, hover * 0.12);
            paint.clip(x, y, done, HEIGHT);
            paint.round(x, y, w, HEIGHT, CORNER, lit);
            drawContent(paint, sound, x, y, w, Look.PANEL, Look.mix(lit, Look.PANEL, 0.8), Look.mix(lit, Look.PANEL, 0.8), Look.mix(lit, Look.PANEL, 0.16), time);
            paint.unclip();
        }
        boolean marked = id.equals(current) || panel.isOpen(id);
        paint.outline(x, y, w, HEIGHT, CORNER, marked ? Look.TEXT : playing != null ? Look.alpha(color, 0.5) : Look.mix(Look.LINE, Look.STRONG_LINE, hover));
        if (hover > 0.02) {
            double at = x + w - 32;
            boolean over = playing != null && at + 12 < x + w * playing.progress();
            ui.markButton("edit " + id, Icon.EDIT, at, y + 8, Look.alpha(over ? Look.PANEL : Look.TEXT, hover), () -> panel.openSound(id));
            ui.tip("edit " + id, Texts.of("sound.edit"), at, y + 8, 24, 24);
        }
    }

    private void drawContent(Paint paint, Sound sound, double x, double y, double w, int text, int wave, int quiet, int cap, String time) {
        SoundSettings own = core.settingsOf(sound.id());
        double at = y + 11;
        for (String line : paint.lines(Face.BOLD, core.nameOf(sound), w - INSET * 2 - 16, 2)) {
            paint.text(Face.BOLD, line, x + INSET, at, text);
            at += 19;
        }
        paint.wave(x + INSET, y + 60, w - INSET * 2, 26, wave(sound.id()), 1, wave, wave);
        double bottom = y + HEIGHT - 27;
        Shape shape = core.library().shape(sound.id());
        String length = !time.isEmpty() ? time : shape == null ? "" : Texts.time(shape.seconds());
        paint.right(Face.SMALL, length, x + w - INSET, bottom, quiet);
        double left = x + INSET;
        if (!own.keys.isEmpty()) {
            String keys = paint.fit(Face.SMALL, panel.keyText(own.keys), w - INSET * 2 - 80);
            double wide = Math.max(20, paint.width(Face.SMALL, keys) + 12);
            paint.round(left, bottom - 1.5, wide, 20, 5, cap);
            paint.centered(Face.SMALL, keys, left + wide / 2, bottom, text);
            left += wide + 6;
        }
        if (own.onWheel) {
            paint.mark(Icon.STAR, left, bottom + 1, quiet);
            left += 20;
        }
        if (own.loop) {
            paint.mark(Icon.REPEAT, left, bottom + 1, quiet);
        }
    }

    /** What the user typed is not among the sounds, or not only there. */
    private void drawOffer(Ui ui, String typed, double x, double y, double w) {
        Paint paint = ui.paint();
        boolean link = Downloads.isLink(typed);
        double hover = ui.hover("offer", x, y, w, HEIGHT);
        paint.round(x, y, w, HEIGHT, CORNER, Look.alpha(Look.PAD, hover));
        paint.outline(x, y, w, HEIGHT, CORNER, Look.mix(Look.STRONG_LINE, 0x60FFFFFF, hover));
        paint.icon(Icon.DOWNLOAD, x + INSET, y + 13, Look.TEXT);
        paint.text(Face.BOLD, paint.fit(Face.BOLD, Texts.of(link ? "offer.link" : "offer.search"), w - INSET * 2 - 26), x + INSET + 26, y + 12, Look.TEXT);
        String about = refused ? Texts.of("offer.refused") : link || !core.downloads().needsTool() ? typed : typed + "\n" + Texts.of("offer.tool");
        double at = y + 42;
        for (String part : about.split("\n")) {
            at += ui.note(part, x + INSET, at, w - INSET * 2, part.equals(typed) && about.contains("\n") ? 1 : 3) + 3;
        }
        ui.zone("offer", x, y, w, HEIGHT, this::download);
    }

    private void drawDownload(Ui ui, Download download, int index, double x, double y, double w) {
        Paint paint = ui.paint();
        Download.Step step = download.step();
        boolean failed = step == Download.Step.FAILED || step == Download.Step.CANCELLED;
        paint.round(x, y, w, HEIGHT, CORNER, Look.PAD);
        double part = switch (step) {
            case TOOL, LOADING -> download.progress();
            case SAVING, DONE -> 1;
            default -> 0;
        };
        double filled = failed ? 0 : ui.ease("download " + System.identityHashCode(download), part);
        paint.clip(x, y, w * filled, HEIGHT);
        paint.round(x, y, w, HEIGHT, CORNER, Look.HOVER);
        paint.unclip();
        if (step == Download.Step.SEARCHING) {
            // How long this takes is unknown, so a light runs over the pad.
            double band = w * 0.35;
            double from = (w + band) * (System.currentTimeMillis() % 1400) / 1400 - band;
            double start = Math.max(0, from);
            paint.clip(x + start, y, Math.min(w, from + band) - start, HEIGHT);
            paint.round(x, y, w, HEIGHT, CORNER, Look.HOVER);
            paint.unclip();
        }
        paint.outline(x, y, w, HEIGHT, CORNER, Look.LINE);
        double at = y + 11;
        for (String line : paint.lines(Face.BOLD, download.title().replaceFirst("^https?://(www\\.)?", ""), w - INSET * 2 - 16, failed ? 1 : 2)) {
            paint.text(Face.BOLD, line, x + INSET, at, Look.TEXT);
            at += 19;
        }
        if (step == Download.Step.FAILED) {
            paint.mark(Icon.WARNING, x + INSET, at + 6, Look.WARNING);
            double top = at + 4;
            for (String line : paint.lines(Face.SMALL, Texts.full(download.problem()), w - INSET * 2 - 20, 4)) {
                paint.text(Face.SMALL, line, x + INSET + 20, top, Look.SOFT);
                top += 18;
            }
        } else {
            boolean measured = step == Download.Step.TOOL || step == Download.Step.LOADING;
            String state = Texts.of("download.step." + step.name().toLowerCase(Locale.ROOT));
            paint.text(Face.SMALL, paint.fit(Face.SMALL, state, w - INSET * 2 - 44), x + INSET, y + HEIGHT - 27, Look.SOFT);
            if (measured) {
                paint.right(Face.SMALL, Texts.percent(download.progress()), x + w - INSET, y + HEIGHT - 27, Look.TEXT);
            }
        }
        ui.markButton("cancel " + index, Icon.CLOSE, x + w - 32, y + 8, Look.SOFT, () -> {
            if (step.isOver()) {
                core.downloads().list().remove(download);
            } else {
                download.cancel();
            }
        });
    }

    // -- keyboard --

    boolean key(int key) {
        List<Sound> sounds = visible();
        if (sounds.isEmpty()) {
            return false;
        }
        int at = sounds.stream().map(Sound::id).toList().indexOf(current);
        int step = switch (key) {
            case KeyCodes.LEFT -> -1;
            case KeyCodes.RIGHT -> 1;
            case KeyCodes.UP -> -columns;
            case KeyCodes.DOWN -> columns;
            default -> 0;
        };
        if (step != 0) {
            int next = at < 0 ? 0 : at + step;
            show(sounds.get(next < 0 || next >= sounds.size() ? at : next).id());
            return true;
        }
        if (at >= 0 && (key == KeyCodes.ENTER || key == KeyCodes.KEYPAD_ENTER)) {
            core.toggle(current);
            return true;
        }
        return false;
    }
}
