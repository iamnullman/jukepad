package dev.nullman.jukepad.audio;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/** The sounds that are playing right now. Safe to use from the game and from the voice chat thread. */
public final class Mixer {

    /** @param length 0 while the file is still being read */
    public record Playing(String id, int position, int length) {

        public double progress() {
            return length == 0 ? 0 : Math.min(1, (double) position / length);
        }
    }

    private static final class Voice {
        private final String id;
        private final Clip clip;
        private volatile float volume;
        private volatile boolean loop;
        private int position;

        private Voice(String id, Clip clip, float volume, boolean loop) {
            this.id = id;
            this.clip = clip;
            this.volume = volume;
            this.loop = loop;
        }
    }

    private final ClipCache cache;
    private final Consumer<String> onFailure;
    private final List<Voice> voices = new ArrayList<>();
    private long lastMix = System.nanoTime();

    public Mixer(ClipCache cache, Consumer<String> onFailure) {
        this.cache = cache;
        this.onFailure = onFailure;
    }

    /** Starts the sound, or stops it when it is playing. Returns whether it plays now. */
    public synchronized boolean toggle(String id, Path file, float volume, boolean loop, boolean together) {
        if (stop(id)) {
            return false;
        }
        if (!together) {
            voices.clear();
        }
        if (voices.isEmpty()) {
            lastMix = System.nanoTime();
        }
        voices.add(new Voice(id, cache.open(file), volume, loop));
        return true;
    }

    public synchronized boolean stop(String id) {
        return voices.removeIf(voice -> voice.id.equals(id));
    }

    public synchronized void stopAll() {
        voices.clear();
    }

    /** Stops sounds whose files are gone. */
    public synchronized void keepOnly(Collection<String> ids) {
        voices.removeIf(voice -> !ids.contains(voice.id));
    }

    /** Applies new settings to a sound that is already playing. */
    public synchronized void change(String id, float volume, boolean loop) {
        for (Voice voice : voices) {
            if (voice.id.equals(id)) {
                voice.volume = volume;
                voice.loop = loop;
            }
        }
    }

    public synchronized List<Playing> playing() {
        return voices.stream()
                .map(voice -> new Playing(voice.id, voice.position, voice.clip.isComplete() ? voice.clip.length() : 0))
                .toList();
    }

    public synchronized boolean isPlaying(String id) {
        return voices.stream().anyMatch(voice -> voice.id.equals(id));
    }

    public synchronized boolean isIdle() {
        return voices.isEmpty();
    }

    /** True when sounds are waiting but the voice chat has not asked for audio for this long. */
    public synchronized boolean isStuck(long nanos) {
        return !voices.isEmpty() && System.nanoTime() - lastMix > nanos;
    }

    /** Adds the next block of every sound. Returns false when there was nothing to add. */
    public boolean mixInto(int[] block) {
        List<String> failed = new ArrayList<>();
        boolean mixed = false;
        synchronized (this) {
            lastMix = System.nanoTime();
            for (Iterator<Voice> it = voices.iterator(); it.hasNext(); ) {
                Voice voice = it.next();
                int filled = 0;
                while (filled < block.length) {
                    boolean complete = voice.clip.isComplete();
                    int count = voice.clip.mixInto(voice.position, block, filled, voice.volume);
                    filled += count;
                    voice.position += count;
                    if (voice.position < voice.clip.length()) {
                        continue;
                    }
                    if (!complete) {
                        break;
                    }
                    if (voice.clip.isFailed()) {
                        failed.add(voice.id);
                    }
                    if (!voice.loop || voice.clip.isFailed() || voice.clip.length() == 0) {
                        it.remove();
                        break;
                    }
                    voice.position = 0;
                }
                mixed |= filled > 0;
            }
        }
        failed.forEach(onFailure);
        return mixed;
    }

    public static short[] toSamples(int[] block, float volume) {
        short[] out = new short[block.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = (short) Math.clamp(Math.round(block[i] * volume), Short.MIN_VALUE, Short.MAX_VALUE);
        }
        return out;
    }
}
