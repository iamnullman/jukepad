package dev.nullman.jukepad.ui;

import java.util.Arrays;
import java.util.Locale;

import dev.nullman.jukepad.Core;
import dev.nullman.jukepad.config.Settings;
import dev.nullman.jukepad.live.LiveAudio;
import dev.nullman.jukepad.live.LiveSource;

/** Sends what plays on this computer straight into the voice chat. */
final class LiveStrip {

    static final double HEIGHT = 66;
    private static final Icon[] ICONS = {Icon.MUSIC, Icon.BROWSER, Icon.COMPUTER};

    private final Panel panel;
    private final Core core;

    LiveStrip(Panel panel) {
        this.panel = panel;
        this.core = panel.core;
    }

    private static String sourceKey(LiveSource source) {
        return "live.source." + source.name().toLowerCase(Locale.ROOT);
    }

    /** One line that says what is going on. */
    static String headline(Core core, Core.LiveStatus status) {
        String source = Texts.of(sourceKey(core.settings().liveSource));
        return switch (status.state()) {
            case OFF -> Texts.of("live.off");
            case WAITING -> Texts.of("live.waiting", source);
            case SILENT -> Texts.of(isTurnedDown(status) ? "live.turned_down" : "live.silent", source);
            case FAILED -> Texts.of("live.failed");
            case PLAYING -> status.song().isEmpty() ? Texts.of("live.playing", source) : status.song();
        };
    }

    /** Spotify only names a song in its title while it plays, so silence then means that its own volume is at zero. */
    private static boolean isTurnedDown(Core.LiveStatus status) {
        return status.state() == LiveAudio.State.SILENT && !status.song().isEmpty();
    }

    void draw(Ui ui, double x, double y, double w) {
        Paint paint = ui.paint();
        Settings settings = core.settings();
        Core.LiveStatus status = core.liveStatus();
        boolean sounding = status.state() == LiveAudio.State.PLAYING;
        double top = y + (HEIGHT - Ui.CONTROL) / 2;

        LiveSource[] sources = LiveSource.values();
        String[] labels = Arrays.stream(sources).map(source -> Texts.of(sourceKey(source))).toArray(String[]::new);
        double wide = ui.segments("source", labels, ICONS, x, top, w >= 1000 ? 340 : 0, settings.liveSource.ordinal(), number -> {
            settings.liveSource = sources[number];
            core.save();
            if (core.live().isOn()) {
                core.live().start(sources[number]);
            }
        });

        String label = Texts.of(status.isOn() ? "live.stop" : "live.start");
        double right = x + w - ui.buttonWidth(label, Icon.RADIO);
        ui.button("live", label, status.isOn() ? Icon.STOP : Icon.RADIO, right, top, x + w - right, status.isOn() ? Ui.Kind.LIVE : Ui.Kind.QUIET, true,
                core::toggleLive);
        right -= 8;
        if (!status.song().isEmpty()) {
            right -= Ui.CONTROL;
            ui.iconButton("save_song", Icon.DOWNLOAD, right, top, Texts.of("live.save"), false, () -> core.downloads().add(status.song()));
            right -= 8;
        }
        if (status.isOn() && w >= 900) {
            right -= 120;
            double[] levels = new double[status.levels().length];
            for (int i = 0; i < levels.length; i++) {
                levels[i] = Math.sqrt(status.levels()[i]);
            }
            paint.wave(right, top + 2, 112, Ui.CONTROL - 4, levels, 1, sounding ? Look.LIVE : Look.HOVER, Look.HOVER);
            right -= 8;
        }

        double left = x + wide + 18;
        double room = right - left;
        if (status.isOn()) {
            double pulse = sounding ? 0.75 + 0.25 * Math.sin(ui.now() / 320.0) : 1;
            paint.round(left, top + 4.5, 8, 8, 4, Look.alpha(sounding ? Look.LIVE : Look.MUTED, pulse));
        }
        double shift = status.isOn() ? 16 : 0;
        paint.text(Face.BOLD, paint.fit(Face.BOLD, headline(core, status), room - shift), left + shift, top - 2, status.isOn() ? Look.TEXT : Look.SOFT);
        String about = Texts.of(isTurnedDown(status) ? "live.turned_down.about" : sourceKey(settings.liveSource) + ".about");
        String shown = paint.fit(Face.SMALL, about, room);
        paint.text(Face.SMALL, shown, left, top + 19, Look.MUTED);
        if (!shown.equals(about)) {
            ui.tip("live_about", about, left, top - 2, room, Ui.CONTROL + 4);
        }
    }
}
