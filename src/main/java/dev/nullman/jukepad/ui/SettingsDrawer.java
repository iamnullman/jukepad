package dev.nullman.jukepad.ui;

import java.util.Arrays;
import java.util.List;

import dev.nullman.jukepad.Core;
import dev.nullman.jukepad.config.Settings;
import dev.nullman.jukepad.config.Settings.Corner;
import dev.nullman.jukepad.config.Settings.Language;
import dev.nullman.jukepad.config.Settings.Size;
import dev.nullman.jukepad.live.LiveAudio;

/** What applies to all sounds. */
final class SettingsDrawer {

    private static final double GROUP = 22;

    private final Panel panel;
    private final Core core;
    private final Ui.Scroll scroll = new Ui.Scroll();
    private double content = 800;

    SettingsDrawer(Panel panel) {
        this.panel = panel;
        this.core = panel.core;
    }

    void draw(Ui ui, double x, double y, double w, double h) {
        ui.scroll(scroll, x - 4, y, w + 20, h, content, start -> content = drawAll(ui, x, start + 20, w) - start + 16);
    }

    private double drawAll(Ui ui, double x, double y, double w) {
        Paint paint = ui.paint();
        paint.text(Face.TITLE, Texts.of("settings"), x, y + 4, Look.TEXT);
        ui.iconButton("drawer_close", Icon.CLOSE, x + w - 34, y, Texts.of("close"), false, panel::closeDrawer);
        double at = drawPlaying(ui, x, y + 50, w) + GROUP;
        if (LiveAudio.isSupported()) {
            at = drawLive(ui, x, at, w) + GROUP;
        }
        at = drawLook(ui, x, at, w) + GROUP;
        return drawKeys(ui, x, at, w);
    }

    private double heading(Paint paint, String key, double x, double y) {
        paint.text(Face.BOLD, Texts.of(key), x, y, Look.TEXT);
        return y + 26;
    }

    private double drawPlaying(Ui ui, double x, double y, double w) {
        Settings settings = core.settings();
        double at = heading(ui.paint(), "settings.playing", x, y);
        ui.toggle("hear_self", Texts.of("settings.hear_self"), x, at, w, settings.hearSelf, () -> {
            settings.hearSelf = !settings.hearSelf;
            core.save();
        });
        ui.toggle("while_muted", Texts.of("settings.while_muted"), x, at + 32, w, settings.playWhileMuted, () -> {
            settings.playWhileMuted = !settings.playWhileMuted;
            core.save();
        });
        ui.toggle("together", Texts.of("settings.together"), x, at + 64, w, settings.together, () -> {
            settings.together = !settings.together;
            core.save();
        });
        ui.slider("minutes", Texts.of("settings.minutes"), Texts.of("settings.minutes.value", settings.maxMinutes), x, at + 104, w,
                (settings.maxMinutes - 1) / 29.0, value -> {
                    settings.maxMinutes = 1 + (int) Math.round(value * 29);
                    core.save();
                });
        return at + 148;
    }

    private double drawLive(Ui ui, double x, double y, double w) {
        Settings settings = core.settings();
        double at = heading(ui.paint(), "settings.live", x, y) + 2;
        ui.slider("live_volume", Texts.of("live.volume"), Texts.percent(settings.liveVolume), x, at, w, settings.liveVolume / 2, value -> {
            settings.liveVolume = Panel.snap(value * 2);
            core.save();
        });
        at += 48;
        ui.toggle("levelling", Texts.of("live.levelling"), x, at, w, settings.liveLevelling, () -> {
            settings.liveLevelling = !settings.liveLevelling;
            core.save();
        });
        return at + 32 + ui.note(Texts.of("live.levelling.about"), x, at + 32, w, 2);
    }

    private double drawLook(Ui ui, double x, double y, double w) {
        Paint paint = ui.paint();
        Settings settings = core.settings();
        double at = heading(paint, "settings.look", x, y) + 4;

        paint.text(Face.TEXT, Texts.of("settings.language"), x, at, Look.SOFT);
        at += 26;
        String[] languages = Arrays.stream(Language.values()).map(one -> Texts.of("settings.language." + name(one))).toArray(String[]::new);
        ui.segments("language", languages, null, x, at, w, settings.language.ordinal(), number -> {
            settings.language = Language.values()[number];
            panel.host.languageChanged();
            core.save();
        });
        at += 46;
        paint.text(Face.TEXT, Texts.of("settings.size"), x, at, Look.SOFT);
        at += 26;
        String[] sizes = Arrays.stream(Size.values()).map(one -> Texts.of("settings.size." + name(one))).toArray(String[]::new);
        ui.segments("size", sizes, null, x, at, w, settings.size.ordinal(), number -> {
            settings.size = Size.values()[number];
            core.save();
        });
        at += 48;
        drawCorner(ui, x, at, w);
        return at + 60;
    }

    /** A small screen; the corners are the choices. */
    private void drawCorner(Ui ui, double x, double y, double w) {
        Paint paint = ui.paint();
        Settings settings = core.settings();
        double wide = 96;
        double high = 56;
        double left = x + w - wide;
        paint.text(Face.TEXT, paint.fit(Face.TEXT, Texts.of("settings.hud"), w - wide - 12), x, y + 6, Look.SOFT);
        paint.text(Face.SMALL, paint.fit(Face.SMALL, Texts.of("settings.hud." + name(settings.hud)), w - wide - 12), x, y + 28, Look.TEXT);
        paint.round(left, y, wide, high, 7, Look.PAD);
        paint.outline(left, y, wide, high, 7, Look.STRONG_LINE);
        for (Corner corner : List.of(Corner.TOP_LEFT, Corner.TOP_RIGHT, Corner.BOTTOM_LEFT, Corner.BOTTOM_RIGHT)) {
            boolean right = corner == Corner.TOP_RIGHT || corner == Corner.BOTTOM_RIGHT;
            boolean bottom = corner == Corner.BOTTOM_LEFT || corner == Corner.BOTTOM_RIGHT;
            double cx = left + (right ? wide / 2 : 0);
            double cy = y + (bottom ? high / 2 : 0);
            String key = "corner " + corner;
            boolean on = settings.hud == corner;
            double hover = ui.hover(key, cx, cy, wide / 2, high / 2);
            paint.round(right ? left + wide - 40 : left + 6, bottom ? y + high - 16 : y + 6, 34, 10, 3,
                    on ? Look.TEXT : Look.mix(Look.HOVER, Look.MUTED, hover));
            ui.zone(key, cx, cy, wide / 2, high / 2, () -> {
                settings.hud = settings.hud == corner ? Corner.OFF : corner;
                core.save();
            });
        }
    }

    private double drawKeys(Ui ui, double x, double y, double w) {
        Paint paint = ui.paint();
        double at = heading(paint, "settings.keys", x, y);
        for (Panel.Shortcuts shortcut : panel.host.shortcuts()) {
            String key = shortcut.key().isEmpty() ? Texts.of("settings.keys.none") : shortcut.key();
            double wide = Math.max(24, paint.width(Face.SMALL, key) + 14);
            paint.text(Face.TEXT, paint.fit(Face.TEXT, shortcut.name(), w - wide - 10), x, at + 3, Look.SOFT);
            if (!shortcut.key().isEmpty()) {
                paint.round(x + w - wide, at + 2, wide, 22, 5, Look.RAISED);
            }
            paint.centered(Face.SMALL, key, x + w - wide / 2, at + 4.5, shortcut.key().isEmpty() ? Look.MUTED : Look.TEXT);
            at += 30;
        }
        return at + 4 + ui.note(Texts.of("settings.keys.about"), x, at + 4, w, 3);
    }

    private static String name(Enum<?> value) {
        return value.name().toLowerCase(java.util.Locale.ROOT);
    }
}
