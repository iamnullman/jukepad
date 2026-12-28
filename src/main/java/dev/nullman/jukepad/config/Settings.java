package dev.nullman.jukepad.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.nullman.jukepad.live.LiveSource;

/** Everything the user can change, as it is written to the file. Only the game thread changes it. */
public final class Settings {

    public enum Corner {
        TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, OFF
    }

    public enum Language {
        /** The one the game runs in. */
        GAME, TURKISH, ENGLISH
    }

    public enum Size {
        NORMAL(1), LARGE(1.25), HUGE(1.5);

        public final double factor;

        Size(double factor) {
            this.factor = factor;
        }
    }

    public static final class SoundSettings {
        /** Empty for the name of the file. */
        public String name = "";
        public float volume = 1;
        /** Which of the pad colours, or below 0 when none was given yet. */
        public int color = -1;
        public boolean loop;
        public boolean onWheel;
        public List<Integer> keys = new ArrayList<>();
    }

    public volatile float othersVolume = 0.6f;
    public volatile float ownVolume = 0.4f;
    public volatile boolean hearSelf = true;
    public volatile boolean playWhileMuted = false;
    public volatile boolean together = false;
    public Corner hud = Corner.TOP_LEFT;
    public Language language = Language.GAME;
    public Size size = Size.NORMAL;

    public LiveSource liveSource = LiveSource.SPOTIFY;
    public volatile float liveVolume = 0.6f;
    public volatile boolean liveLevelling = true;

    public int maxMinutes = 15;

    /** By file name. */
    public Map<String, SoundSettings> sounds = new LinkedHashMap<>();

    /** Repairs what a hand-edited file may have left out or overdone. */
    Settings checked() {
        othersVolume = volume(othersVolume, 0.6f);
        ownVolume = volume(ownVolume, 0.4f);
        liveVolume = volume(liveVolume, 0.6f);
        maxMinutes = Math.clamp(maxMinutes, 1, 30);
        if (hud == null) {
            hud = Corner.TOP_LEFT;
        }
        if (language == null) {
            language = Language.GAME;
        }
        if (size == null) {
            size = Size.NORMAL;
        }
        if (liveSource == null) {
            liveSource = LiveSource.SPOTIFY;
        }
        if (sounds == null) {
            sounds = new LinkedHashMap<>();
        }
        sounds.values().removeIf(java.util.Objects::isNull);
        for (SoundSettings sound : sounds.values()) {
            sound.volume = volume(sound.volume, 1);
            sound.name = sound.name == null ? "" : sound.name;
            sound.keys = sound.keys == null ? new ArrayList<>() : new ArrayList<>(sound.keys);
            sound.keys.removeIf(java.util.Objects::isNull);
        }
        return this;
    }

    private static float volume(float value, float otherwise) {
        return Float.isFinite(value) ? Math.clamp(value, 0, 2) : otherwise;
    }
}
