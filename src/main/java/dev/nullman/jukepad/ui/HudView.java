package dev.nullman.jukepad.ui;

import java.util.List;

import dev.nullman.jukepad.Core;
import dev.nullman.jukepad.audio.Mixer;
import dev.nullman.jukepad.config.Settings.Corner;
import dev.nullman.jukepad.live.LiveAudio;

/** Reminds the user during the game that others hear something. */
public final class HudView {

    private static final double HEIGHT = 34;
    private static final double GAP = 6;
    private static final double EDGE = 14;
    private static final double WIDEST = 300;
    private static final int MOST = 3;

    private HudView() {
    }

    public static void draw(Core core, Paint paint, int width, int height) {
        Corner corner = core.settings().hud;
        if (corner == Corner.OFF) {
            return;
        }
        Core.LiveStatus live = core.liveStatus();
        List<Mixer.Playing> playing = core.mixer().playing();
        int lines = Math.min(MOST, playing.size()) + (live.isOn() ? 1 : 0);
        double w = width / paint.scale();
        double h = height / paint.scale();
        boolean top = corner == Corner.TOP_LEFT || corner == Corner.TOP_RIGHT;
        boolean left = corner == Corner.TOP_LEFT || corner == Corner.BOTTOM_LEFT;
        double y = top ? EDGE : h - EDGE - lines * (HEIGHT + GAP) + GAP;
        if (live.isOn()) {
            boolean sounding = live.state() == LiveAudio.State.PLAYING;
            chip(paint, Icon.RADIO, LiveStrip.headline(core, live), sounding ? Look.LIVE : Look.MUTED, -1, left, w, y);
            y += HEIGHT + GAP;
        }
        for (int i = 0; i < Math.min(MOST, playing.size()); i++) {
            Mixer.Playing sound = playing.get(i);
            String more = i == MOST - 1 && playing.size() > MOST ? " +" + (playing.size() - MOST) : "";
            String name = core.library().find(sound.id()).map(core::nameOf).orElse(sound.id());
            chip(paint, Icon.PLAY, name + more, Look.sound(core.colorOf(sound.id())), sound.progress(), left, w, y);
            y += HEIGHT + GAP;
        }
    }

    private static void chip(Paint paint, Icon icon, String text, int color, double progress, boolean left, double screen, double y) {
        String shown = paint.fit(Face.TEXT, text, WIDEST - 48);
        double w = Math.max(120, Math.ceil(paint.width(Face.TEXT, shown)) + 48);
        double x = left ? EDGE : screen - EDGE - w;
        paint.round(x, y, w, HEIGHT, 8, Look.alpha(Look.PANEL, 0.86));
        if (progress >= 0) {
            paint.clip(x, y, w * progress, HEIGHT);
            paint.round(x, y, w, HEIGHT, 8, Look.alpha(color, 0.26));
            paint.unclip();
        }
        paint.mark(icon, x + 12, y + 10, color);
        paint.text(Face.TEXT, shown, x + 34, y + 7, Look.TEXT);
    }
}
