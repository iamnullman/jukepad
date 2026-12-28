package dev.nullman.jukepad.ui;

import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

import dev.nullman.jukepad.Core;
import dev.nullman.jukepad.audio.Mixer;
import dev.nullman.jukepad.config.Settings;
import dev.nullman.jukepad.library.Sound;
import dev.nullman.jukepad.live.LiveAudio;

/** The menu. Knows nothing about Minecraft, so tests can draw and use it without the game. */
public final class Panel {

    /** What the menu needs from the game. */
    public interface Host extends Ui.Clipboard {
        void open(Path folder);

        void close();

        String keyName(int key);

        /** What the game itself does with this key, or empty. */
        String gameUse(int key);

        /** Name and key of the shortcuts that are set in the game's own controls. */
        List<Shortcuts> shortcuts();

        void languageChanged();
    }

    /** @param key empty when none is set */
    public record Shortcuts(String name, String key) {
    }

    private enum Drawer {
        NONE, SOUND, SETTINGS
    }

    private static final double WIDEST = 1240;
    private static final double HIGHEST = 760;
    private static final double CORNER = 14;
    private static final double PADDING = 20;
    private static final double HEADER = 68;
    private static final double FOOTER = 58;
    private static final double SIDE = 332;
    private static final long LOOK_AGAIN = 2000;

    final Core core;
    final Host host;
    final Ui ui = new Ui();
    final PadGrid pads;
    private final LiveStrip live;
    private final SoundDrawer sound;
    private final SettingsDrawer settings;
    private Drawer drawer = Drawer.NONE;
    private long lookedAt;
    private double left;
    private double top;

    public Panel(Core core, Host host) {
        this.core = core;
        this.host = host;
        pads = new PadGrid(this);
        live = new LiveStrip(this);
        sound = new SoundDrawer(this);
        settings = new SettingsDrawer(this);
    }

    public static int scaleFor(Core core, int width, int height) {
        return Paint.scaleFor(width, height, core.settings().size.factor);
    }

    void openSound(String id) {
        sound.choose(id);
        drawer = Drawer.SOUND;
        ui.focus(null);
    }

    void openSettings() {
        sound.cancelCapture();
        drawer = drawer == Drawer.SETTINGS ? Drawer.NONE : Drawer.SETTINGS;
    }

    void closeDrawer() {
        sound.cancelCapture();
        drawer = Drawer.NONE;
        ui.focus(null);
    }

    boolean isOpen(String id) {
        return drawer == Drawer.SOUND && sound.chosen().equals(id);
    }

    /** All sizes in screen pixels. */
    public void draw(Paint paint, int width, int height, double mouseX, double mouseY) {
        double scale = paint.scale();
        double w = Math.min(width / scale - 40, WIDEST);
        double h = Math.min(height / scale - 40, HIGHEST);
        left = Math.floor((width / scale - w) / 2);
        top = Math.floor((height / scale - h) / 2);
        paint.origin((int) (left * scale), (int) (top * scale));
        ui.begin(paint, mouseX / scale - left, mouseY / scale - top);
        if (ui.now() - lookedAt > LOOK_AGAIN) {
            // Files the user puts into the folder appear by themselves.
            lookedAt = ui.now();
            core.library().refresh();
        }

        paint.round(0, 0, w, h, CORNER, Look.PANEL);
        paint.outline(0, 0, w, h, CORNER, Look.STRONG_LINE);
        drawHeader(paint, w);
        double y = HEADER;
        line(paint, y, w);
        if (LiveAudio.isSupported()) {
            live.draw(ui, PADDING, y, w - PADDING * 2);
            y += LiveStrip.HEIGHT;
            line(paint, y, w);
        }
        double bottom = h - FOOTER;
        Sound open = drawer == Drawer.SOUND ? core.library().find(sound.chosen()).orElse(null) : null;
        boolean side = drawer == Drawer.SETTINGS || open != null;
        double room = side ? w - SIDE : w;
        if (side) {
            paint.rect(room, y + 1, 1, bottom - y - 1, Look.LINE);
            if (open != null) {
                sound.draw(ui, open, room + PADDING, y + 1, SIDE - PADDING * 2, bottom - y - 1);
            } else {
                settings.draw(ui, room + PADDING, y + 1, SIDE - PADDING * 2, bottom - y - 1);
            }
        }
        y = drawWarning(paint, y, room);
        pads.draw(ui, PADDING, y + 1, room - PADDING * 2, bottom - y - 1);
        line(paint, bottom, w);
        drawFooter(paint, w, bottom);
        ui.end(w, h);
        paint.origin(0, 0);
    }

    private static void line(Paint paint, double y, double w) {
        paint.rect(1, y, w - 2, 1, Look.LINE);
    }

    private void drawHeader(Paint paint, double w) {
        Logo.draw(paint, PADDING, 21);
        paint.text(Face.TITLE, "JukePad", PADDING + 36, 21, Look.TEXT);
        double right = w - PADDING - Ui.CONTROL;
        ui.iconButton("close", Icon.CLOSE, right, 17, Texts.of("close"), false, host::close);
        right -= Ui.CONTROL + 4;
        ui.iconButton("settings", Icon.SETTINGS, right, 17, Texts.of("settings"), drawer == Drawer.SETTINGS, this::openSettings);
        right -= Ui.CONTROL + 4;
        ui.iconButton("folder", Icon.FOLDER, right, 17, Texts.of("open_folder"), false, () -> host.open(core.library().folder()));
        double from = PADDING + 36 + paint.width(Face.TITLE, "JukePad") + 28;
        pads.drawSearch(ui, from, 14, right - 16 - from);
    }

    /** Only there when others would hear nothing. */
    private double drawWarning(Paint paint, double y, double w) {
        Core.Voice voice = core.voice();
        String key = switch (voice) {
            case AWAY -> "voice.away";
            case DISABLED -> "voice.disabled";
            case STUCK -> "voice.stuck";
            case MUTED -> core.settings().playWhileMuted ? "" : "voice.muted";
            case READY -> "";
        };
        if (key.isEmpty()) {
            return y;
        }
        String text = Texts.of(key);
        String shown = paint.fit(Face.TEXT, text, w - PADDING * 2 - 36);
        paint.round(PADDING, y + 11, w - PADDING * 2, 36, Ui.CORNER, Look.mix(Look.PANEL, Look.WARNING, 0.1));
        paint.mark(voice == Core.Voice.MUTED ? Icon.MIC_OFF : Icon.WARNING, PADDING + 12, y + 22, Look.WARNING);
        paint.text(Face.TEXT, shown, PADDING + 36, y + 19, Look.mix(Look.TEXT, Look.WARNING, 0.35));
        if (!shown.equals(text)) {
            ui.tip("warning", text, PADDING, y + 11, w - PADDING * 2, 36);
        }
        return y + 47;
    }

    /** What others hear right now, and how loud. */
    private void drawFooter(Paint paint, double w, double y) {
        Settings values = core.settings();
        List<Mixer.Playing> playing = core.mixer().playing();
        boolean any = !playing.isEmpty() || core.liveStatus().isOn();
        double middle = y + 1 + (FOOTER - 1) / 2;
        String label = Texts.of("stop_all");
        double wide = ui.buttonWidth(label, Icon.STOP);
        double right = w - PADDING - wide;
        ui.button("stop_all", label, Icon.STOP, right, middle - Ui.CONTROL / 2, wide, Ui.Kind.QUIET, any, core::stopAll);
        double track = w >= 1000 ? 110 : 72;
        right = level("others_volume", Icon.OTHERS, "volume.others", right - 26, middle, track, values.othersVolume, value -> values.othersVolume = value);
        right = level("own_volume", Icon.HEADPHONES, "volume.own", right - 22, middle, track, values.ownVolume, value -> values.ownVolume = value);

        double room = right - 24 - PADDING;
        double line = middle - Face.TEXT.line / 2.0;
        if (playing.isEmpty()) {
            paint.text(Face.TEXT, paint.fit(Face.TEXT, Texts.of("idle"), room), PADDING, line, Look.MUTED);
            return;
        }
        Mixer.Playing first = playing.getFirst();
        String more = playing.size() > 1 ? " +" + (playing.size() - 1) : "";
        String name = core.library().find(first.id()).map(core::nameOf).orElse(first.id());
        paint.round(PADDING, middle - 4, 8, 8, 4, Look.sound(core.colorOf(first.id())));
        paint.text(Face.TEXT, paint.fit(Face.TEXT, name, room - 18 - paint.width(Face.TEXT, more)) + more, PADDING + 18, line, Look.TEXT);
    }

    private interface Change {
        void to(float value);
    }

    /** An icon, a slider and its value. @return the left end */
    private double level(String key, Icon icon, String about, double right, double middle, double track, float volume, Change change) {
        Paint paint = ui.paint();
        double value = 38;
        double x = right - value - track - 8 - 26;
        paint.icon(icon, x, middle - Icon.SIZE / 2.0, Look.SOFT);
        ui.track(key, x + 28, middle - 9, track, volume / 2, place -> {
            change.to(snap(place * 2));
            core.save();
        });
        paint.right(Face.SMALL, Texts.percent(volume), right, middle - Face.SMALL.line / 2.0, Look.SOFT);
        ui.tip(key, Texts.of(about), x, middle - 14, right - x, 28);
        return x;
    }

    /** 100 percent is easy to hit. */
    static float snap(double volume) {
        return Math.abs(volume - 1) < 0.04 ? 1 : (float) Math.round(volume * 100) / 100;
    }

    String keyText(List<Integer> keys) {
        return keys.stream().sorted(Comparator.comparing((Integer key) -> !KeyCodes.isModifier(key)))
                .map(key -> KeyCodes.isModifier(key) ? Texts.of("key." + key) : host.keyName(key)).reduce((a, b) -> a + " + " + b).orElse("");
    }

    // -- input; places in screen pixels --

    public Ui.Pointer pointer() {
        return ui.pointer();
    }

    /** @param alternative the right mouse button */
    public void press(double x, double y, double scale, boolean alternative) {
        if (!sound.cancelCapture()) {
            ui.press(x / scale - left, y / scale - top, alternative);
        }
    }

    public void drag(double x, double scale) {
        ui.drag(x / scale - left);
    }

    public void release() {
        ui.release();
    }

    public void scroll(double x, double y, double scale, double amount) {
        ui.scroll(x / scale - left, y / scale - top, amount);
    }

    /** Returns true when the key was used. */
    public boolean key(int key, boolean shift, Shortcut shortcut) {
        if (sound.capture(key)) {
            return true;
        }
        if (key == KeyCodes.ESCAPE) {
            if (pads.isSearching()) {
                ui.focus(null);
                pads.clear();
            } else if (ui.focus() != null) {
                ui.focus(null);
            } else if (drawer != Drawer.NONE) {
                closeDrawer();
            } else {
                host.close();
            }
            return true;
        }
        if (shortcut == Shortcut.PASTE && ui.focus() == null) {
            pads.startSearch(ui);
        }
        if (key >= KeyCodes.RIGHT && key <= KeyCodes.UP) {
            ui.unmark();
        }
        return ui.key(key, shift, host, shortcut) || pads.key(key);
    }

    public boolean keyReleased(int key) {
        return sound.finishCapture();
    }

    public boolean type(String text) {
        if (sound.isCapturing()) {
            return true;
        }
        if (ui.focus() == null && !text.isBlank()) {
            // Typing anywhere searches.
            pads.startSearch(ui);
        }
        return ui.type(text);
    }

    public void closed() {
        core.saveNow();
    }
}
