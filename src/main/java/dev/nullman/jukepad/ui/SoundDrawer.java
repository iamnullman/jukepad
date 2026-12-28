package dev.nullman.jukepad.ui;

import java.util.ArrayList;
import java.util.List;

import dev.nullman.jukepad.Core;
import dev.nullman.jukepad.audio.Mixer;
import dev.nullman.jukepad.audio.Shape;
import dev.nullman.jukepad.config.Settings.SoundSettings;
import dev.nullman.jukepad.library.Sound;

/** Everything that can be set for one sound. */
final class SoundDrawer {

    private static final int MOST_KEYS = 4;
    private static final long SURE_FOR = 3000;

    private final Panel panel;
    private final Core core;
    private final TextBox name = new TextBox(60);
    private final Ui.Scroll scroll = new Ui.Scroll();
    private String chosen = "";
    /** The keys pressed so far, or null. */
    private List<Integer> captured;
    private String tookFrom = "";
    private long askedAt;

    SoundDrawer(Panel panel) {
        this.panel = panel;
        this.core = panel.core;
        name.onChange(() -> {
            core.settingsOf(chosen).name = name.text().strip();
            core.save();
        });
        name.onEnter(() -> panel.ui.focus(null));
    }

    String chosen() {
        return chosen;
    }

    void choose(String id) {
        if (!id.equals(chosen)) {
            chosen = id;
            tookFrom = "";
            captured = null;
            askedAt = 0;
            scroll.top();
        }
        core.library().find(id).ifPresent(sound -> name.set(core.nameOf(sound)));
    }

    void draw(Ui ui, Sound sound, double x, double y, double w, double h) {
        SoundSettings own = core.settingsOf(sound.id());
        String note = keyNote(own);
        double content = 478 + ui.paint().lines(Face.SMALL, note, w, 3).size() * 18;
        ui.scroll(scroll, x - 4, y, w + 20, h, content, start -> drawContent(ui, sound, own, note, x, start + 20, w));
    }

    private void drawContent(Ui ui, Sound sound, SoundSettings own, String note, double x, double y, double w) {
        Paint paint = ui.paint();
        String id = sound.id();
        int color = Look.sound(own.color);
        Mixer.Playing playing = core.mixer().playing().stream().filter(one -> one.id().equals(id)).findFirst().orElse(null);

        name.draw(ui, "name", sound.title(), x, y, w - 42, 36, Face.BOLD, null, 0);
        ui.iconButton("drawer_close", Icon.CLOSE, x + w - 34, y + 1, Texts.of("close"), false, panel::closeDrawer);
        double at = y + 52;

        paint.wave(x, at, w, 60, panel.pads.wave(id), playing == null ? 1 : playing.progress(), color, Look.mix(Look.PANEL, color, 0.35));
        at += 68;
        Shape shape = core.library().shape(id);
        if (shape != null) {
            paint.text(Face.SMALL, Texts.time(playing == null ? 0 : shape.seconds() * playing.progress()), x, at, Look.MUTED);
            paint.right(Face.SMALL, Texts.time(shape.seconds()), x + w, at, Look.MUTED);
        }
        at += 26;
        ui.button("play", Texts.of(playing == null ? "sound.play" : "sound.stop"), playing == null ? Icon.PLAY : Icon.STOP, x, at, w,
                playing == null ? Ui.Kind.MAIN : Ui.Kind.QUIET, true, () -> core.toggle(id));
        at += 52;

        ui.slider("volume", Texts.of("sound.volume"), Texts.percent(own.volume), x, at, w, own.volume / 2, value -> {
            own.volume = Panel.snap(value * 2);
            changed(id, own);
        });
        at += 52;
        ui.toggle("loop", Texts.of("sound.loop"), x, at, w, own.loop, () -> {
            own.loop = !own.loop;
            changed(id, own);
        });
        at += 32;
        ui.toggle("wheel", Texts.of("sound.on_wheel"), x, at, w, own.onWheel, () -> {
            own.onWheel = !own.onWheel;
            core.save();
        });
        at += 44;
        drawColors(ui, own, x, at, w);
        at += 42;
        drawKeys(ui, own, x, at, w);
        at += 42;
        if (!note.isEmpty()) {
            at += ui.note(note, x, at, w, 3);
        }
        at += 14;
        drawDelete(ui, id, x, at, w);
    }

    private void drawColors(Ui ui, SoundSettings own, double x, double y, double w) {
        Paint paint = ui.paint();
        double step = 25;
        paint.text(Face.TEXT, paint.fit(Face.TEXT, Texts.of("sound.color"), w - step * Core.COLORS - 8), x, y + 2, Look.SOFT);
        double left = x + w - step * Core.COLORS + (step - 18) / 2 + 3;
        for (int i = 0; i < Core.COLORS; i++) {
            int number = i;
            double hover = ui.hover("color " + i, left - 3, y, step, 24);
            boolean on = i == own.color;
            double r = on ? 5.5 : 9;
            if (on) {
                paint.round(left, y + 3, 18, 18, 9, Look.sound(i));
                paint.round(left + 2, y + 5, 14, 14, 7, Look.PANEL);
            }
            paint.round(left + 9 - r, y + 12 - r, r * 2, r * 2, r, Look.mix(Look.sound(i), 0xFFFFFFFF, on ? 0 : hover * 0.4));
            ui.zone("color " + i, left - 3, y, step, 24, () -> {
                own.color = number;
                core.save();
            });
            left += step;
        }
    }

    private void drawKeys(Ui ui, SoundSettings own, double x, double y, double w) {
        Paint paint = ui.paint();
        String title = Texts.of("sound.key");
        paint.text(Face.TEXT, title, x, y + 7, Look.SOFT);
        boolean clearable = captured == null && !own.keys.isEmpty();
        String label = captured != null
                ? captured.isEmpty() ? Texts.of("sound.key.press") : panel.keyText(captured)
                : own.keys.isEmpty() ? Texts.of("sound.key.none") : panel.keyText(own.keys);
        double right = x + w - (clearable ? 30 : 0);
        double wide = Math.min(Math.max(120, ui.buttonWidth(label, null)), right - x - paint.width(Face.TEXT, title) - 12);
        ui.button("keys", label, null, right - wide, y, wide, captured != null ? Ui.Kind.MAIN : Ui.Kind.QUIET, true, () -> {
            captured = new ArrayList<>();
            tookFrom = "";
        });
        if (clearable) {
            ui.markButton("keys_clear", Icon.CLOSE, x + w - 24, y + 5, Look.SOFT, () -> {
                own.keys.clear();
                tookFrom = "";
                core.updateCombos();
                core.save();
            });
        }
    }

    /** Deletes the file, so it asks once more. */
    private void drawDelete(Ui ui, String id, double x, double y, double w) {
        boolean sure = ui.now() - askedAt < SURE_FOR;
        String label = Texts.of(sure ? "sound.delete.sure" : "sound.delete");
        double wide = ui.buttonWidth(label, Icon.DELETE);
        Paint paint = ui.paint();
        double hover = ui.hover("delete", x - 8, y, wide, Ui.CONTROL);
        int color = sure ? Look.LIVE : Look.mix(Look.MUTED, Look.TEXT, hover);
        paint.round(x - 8, y, wide, Ui.CONTROL, Ui.CORNER, Look.alpha(Look.RAISED, hover));
        paint.mark(Icon.DELETE, x, y + 10, color);
        paint.text(Face.TEXT, label, x + 22, y + 7, color);
        ui.zone("delete", x - 8, y, wide, Ui.CONTROL, () -> {
            if (sure) {
                askedAt = 0;
                panel.closeDrawer();
                core.delete(id);
            } else {
                askedAt = ui.now();
            }
        });
    }

    private String keyNote(SoundSettings own) {
        if (captured != null) {
            return Texts.of("sound.key.help");
        }
        if (!tookFrom.isEmpty()) {
            return Texts.of("sound.key.taken", tookFrom);
        }
        String use = own.keys.size() == 1 ? panel.host.gameUse(own.keys.getFirst()) : "";
        return use.isEmpty() ? "" : Texts.of("sound.key.game", use);
    }

    private void changed(String id, SoundSettings own) {
        core.mixer().change(id, own.volume, own.loop);
        core.save();
    }

    // -- choosing keys --

    boolean isCapturing() {
        return captured != null;
    }

    boolean cancelCapture() {
        boolean was = captured != null;
        captured = null;
        return was;
    }

    boolean capture(int key) {
        if (captured == null) {
            return false;
        }
        if (key == KeyCodes.ESCAPE) {
            captured = null;
        } else if (key > 0 && !captured.contains(key) && captured.size() < MOST_KEYS && (KeyCodes.isModifier(key) || !panel.host.keyName(key).isEmpty())) {
            captured.add(key);
        }
        return true;
    }

    /** Letting go of the first key ends the choice. */
    boolean finishCapture() {
        if (captured == null || captured.isEmpty()) {
            return captured != null;
        }
        List<Integer> keys = captured;
        captured = null;
        for (Sound other : core.library().sounds()) {
            SoundSettings settings = core.settings().sounds.get(other.id());
            if (settings != null && !other.id().equals(chosen) && settings.keys.size() == keys.size() && settings.keys.containsAll(keys)) {
                settings.keys.clear();
                tookFrom = core.nameOf(other);
            }
        }
        core.settingsOf(chosen).keys = new ArrayList<>(keys);
        core.updateCombos();
        core.save();
        return true;
    }
}
