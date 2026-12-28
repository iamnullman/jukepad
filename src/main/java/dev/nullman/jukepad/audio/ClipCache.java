package dev.nullman.jukepad.audio;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Hands out sounds at once and reads the files on other threads, so the game never waits for them. */
public final class ClipCache {

    public static final int MAX_MINUTES = 30;

    private static final Logger LOGGER = LoggerFactory.getLogger("JukePad");
    private static final int MAX_SAMPLES = MAX_MINUTES * 60 * Resampler.RATE;
    /** About ten minutes of audio, 58 MB. */
    private static final long KEPT_SAMPLES = 10L * 60 * Resampler.RATE;

    private record Key(Path file, long size, long modified) {
    }

    private final Map<Key, Clip> clips = new LinkedHashMap<>(16, 0.75f, true);
    private final ExecutorService readers;

    public ClipCache() {
        AtomicInteger number = new AtomicInteger();
        readers = Executors.newFixedThreadPool(3, task -> {
            Thread thread = new Thread(task, "jukepad-reader-" + number.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
    }

    /** Never waits: the clip fills up while it already plays. */
    public Clip open(Path file) {
        Clip clip = new Clip();
        readers.execute(() -> fill(file, clip));
        return clip;
    }

    private void fill(Path file, Clip clip) {
        try {
            Key key = new Key(file, Files.size(file), Files.getLastModifiedTime(file).toMillis());
            Clip known;
            synchronized (clips) {
                known = clips.get(key);
            }
            if (known != null && !known.isFailed()) {
                clip.shareWith(known);
                return;
            }
            AudioFiles.read(file, samples -> {
                clip.append(samples);
                return clip.length() < MAX_SAMPLES;
            });
            clip.complete();
            remember(key, clip);
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("Could not read {}: {}", file.getFileName(), exception.toString());
            clip.fail();
        } catch (OutOfMemoryError error) {
            LOGGER.warn("Not enough memory for {}", file.getFileName());
            clip.fail();
        }
    }

    private void remember(Key key, Clip clip) {
        synchronized (clips) {
            clips.put(key, clip);
            long total = clips.values().stream().mapToLong(Clip::length).sum();
            for (Iterator<Clip> it = clips.values().iterator(); total > KEPT_SAMPLES && it.hasNext(); ) {
                total -= it.next().length();
                it.remove();
            }
        }
    }
}
