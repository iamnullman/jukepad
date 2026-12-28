package dev.nullman.jukepad;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;

import dev.nullman.jukepad.audio.AudioFiles;
import dev.nullman.jukepad.audio.ClipCache;
import dev.nullman.jukepad.audio.Mixer;
import dev.nullman.jukepad.config.Settings;
import dev.nullman.jukepad.config.SettingsStore;
import dev.nullman.jukepad.download.Codecs;
import dev.nullman.jukepad.download.Download;
import dev.nullman.jukepad.download.Downloads;
import dev.nullman.jukepad.input.Combos;
import dev.nullman.jukepad.library.Sound;
import dev.nullman.jukepad.library.SoundLibrary;
import dev.nullman.jukepad.live.LiveAudio;

/** All parts of the mod that work without Minecraft. Methods belong to the game thread unless they say otherwise. */
public class Core {

    public enum Voice {
        /** Not connected to a server with voice chat. */
        AWAY,
        /** The user switched the voice chat off. */
        DISABLED,
        /** Connected, but no microphone is running, so nothing is sent. */
        STUCK,
        MUTED,
        READY
    }

    /** A short notice for the user; the key names the sentence. */
    public record Notice(String key, String detail) {
    }

    /** @param levels the loudness of the last two seconds from 0 to 1 */
    public record LiveStatus(LiveAudio.State state, String song, float[] levels) {

        public boolean isOn() {
            return state != LiveAudio.State.OFF;
        }
    }

    public static final int COLORS = 8;
    private static final long STUCK_AFTER = 1_500_000_000L;

    private final SettingsStore store;
    private final SoundLibrary library;
    private final Mixer mixer;
    private final LiveAudio live;
    private final Downloads downloads;
    private final Combos combos = new Combos();
    private final ConcurrentLinkedQueue<Runnable> tasks = new ConcurrentLinkedQueue<>();
    private final Deque<Notice> notices = new ArrayDeque<>();
    private volatile Codecs codecs;
    private volatile BooleanSupplier muted;
    private volatile BooleanSupplier disabled;
    private boolean unsaved;
    private long saveAt;

    public Core(Path gameFolder, Path configFolder) {
        store = new SettingsStore(configFolder.resolve("settings.json"));
        library = new SoundLibrary(gameFolder.resolve("sounds"), configFolder.resolve("shapes.json"));
        mixer = new Mixer(new ClipCache(), id -> tasks.add(() -> notify("jukepad.notice.broken", id)));
        live = new LiveAudio(() -> store.get().liveLevelling);
        downloads = new Downloads(library.folder(), configFolder.resolve("tools"), () -> codecs, () -> store.get().maxMinutes, this::downloaded);
        library.onChange(() -> tasks.add(this::soundsChanged));
        library.refresh();
    }

    public Settings settings() {
        return store.get();
    }

    public SoundLibrary library() {
        return library;
    }

    public Mixer mixer() {
        return mixer;
    }

    public LiveAudio live() {
        return live;
    }

    public Downloads downloads() {
        return downloads;
    }

    public Combos combos() {
        return combos;
    }

    // -- sounds --

    public Settings.SoundSettings settingsOf(String id) {
        return settings().sounds.computeIfAbsent(id, key -> new Settings.SoundSettings());
    }

    public String nameOf(Sound sound) {
        Settings.SoundSettings own = settings().sounds.get(sound.id());
        return own == null || own.name.isBlank() ? sound.title() : own.name;
    }

    /** Number of the pad's colour. */
    public int colorOf(String id) {
        Settings.SoundSettings own = settings().sounds.get(id);
        return own == null ? 0 : Math.max(0, own.color);
    }

    /** Files from anywhere on the computer, for example dropped onto the menu. */
    public void addFiles(List<Path> files) {
        List<Path> usable = files.stream().filter(AudioFiles::isSupported).toList();
        if (usable.size() < files.size()) {
            notify("jukepad.notice.unsupported", "");
        }
        library.add(usable);
    }

    public void delete(String id) {
        mixer.stop(id);
        settings().sounds.remove(id);
        save();
        library.find(id).ifPresent(library::delete);
    }

    public List<Sound> wheel() {
        return library.sounds().stream()
                .filter(sound -> settings().sounds.containsKey(sound.id()) && settings().sounds.get(sound.id()).onWheel)
                .toList();
    }

    /** Starts or stops a sound. */
    public void toggle(String id) {
        library.find(id).ifPresent(sound -> {
            if (voice() == Voice.AWAY && !mixer.isPlaying(id)) {
                notify("jukepad.notice.away", "");
                return;
            }
            Settings.SoundSettings own = settingsOf(id);
            mixer.toggle(id, sound.file(), own.volume, own.loop, settings().together);
        });
    }

    public void toggleLive() {
        if (live.isOn()) {
            live.stop();
        } else {
            live.start(settings().liveSource);
        }
    }

    public LiveStatus liveStatus() {
        return new LiveStatus(live.state(), live.song(), live.levels());
    }

    /** Sounds and live audio, everything others can hear. */
    public void stopAll() {
        mixer.stopAll();
        live.stop();
    }

    private void soundsChanged() {
        List<String> ids = library.sounds().stream().map(Sound::id).toList();
        mixer.keepOnly(ids);
        giveColors(ids);
        updateCombos();
    }

    /** New sounds get the colour that is used least, so neighbours look different. */
    private void giveColors(List<String> ids) {
        int[] used = new int[COLORS];
        ids.stream().map(this::settingsOf).filter(own -> own.color >= 0).forEach(own -> used[own.color % COLORS]++);
        for (String id : ids) {
            Settings.SoundSettings own = settingsOf(id);
            if (own.color < 0) {
                own.color = IntStream.range(0, COLORS).boxed().min(Comparator.comparingInt(color -> used[color])).orElse(0);
                used[own.color]++;
                save();
            }
        }
    }

    /** Has to follow every change of keys. */
    public void updateCombos() {
        Map<String, List<Integer>> keys = new HashMap<>();
        for (Sound sound : library.sounds()) {
            Settings.SoundSettings own = settings().sounds.get(sound.id());
            if (own != null) {
                keys.put(sound.id(), own.keys);
            }
        }
        combos.set(keys);
    }

    private void downloaded(Download download) {
        library.refresh();
        tasks.add(() -> notify("jukepad.notice.downloaded", download.title()));
    }

    // -- voice chat, called from its threads --

    public void codecs(Codecs value) {
        codecs = value;
    }

    public void voice(BooleanSupplier isMuted, BooleanSupplier isDisabled) {
        muted = isMuted;
        disabled = isDisabled;
        if (isMuted == null) {
            tasks.add(this::stopAll);
        }
    }

    public Voice voice() {
        BooleanSupplier isMuted = muted;
        BooleanSupplier isDisabled = disabled;
        if (isMuted == null || isDisabled == null) {
            return Voice.AWAY;
        }
        if (isDisabled.getAsBoolean()) {
            return Voice.DISABLED;
        }
        if (mixer.isStuck(STUCK_AFTER)) {
            return Voice.STUCK;
        }
        return isMuted.getAsBoolean() ? Voice.MUTED : Voice.READY;
    }

    // -- every tick --

    public void tick() {
        for (Runnable task; (task = tasks.poll()) != null; ) {
            task.run();
        }
        Voice voice = voice();
        if (!mixer.isIdle() && (voice == Voice.DISABLED || voice == Voice.STUCK)) {
            // Otherwise the sound would jump out minutes later, when the microphone comes back.
            mixer.stopAll();
            notify(voice == Voice.STUCK ? "jukepad.notice.stuck" : "jukepad.notice.disabled", "");
        }
        if (unsaved && System.currentTimeMillis() >= saveAt) {
            saveNow();
        }
    }

    /** Settings changed; sliders call this many times, so it is written a moment later. */
    public void save() {
        unsaved = true;
        saveAt = System.currentTimeMillis() + 800;
    }

    public void saveNow() {
        if (unsaved) {
            unsaved = false;
            if (!store.save()) {
                notify("jukepad.notice.unsaved", "");
            }
        }
    }

    public void notify(String key, String detail) {
        notices.add(new Notice(key, detail));
    }

    /** The next notice to show, or null. */
    public Notice nextNotice() {
        return notices.poll();
    }
}
