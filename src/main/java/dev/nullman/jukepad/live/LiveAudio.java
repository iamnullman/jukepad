package dev.nullman.jukepad.live;

import java.io.IOException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Sends what a program on this computer plays into the voice chat. */
public final class LiveAudio {

    public enum State {
        OFF,
        /** The program is not running. */
        WAITING,
        /** The program is running but plays nothing. */
        SILENT,
        PLAYING,
        FAILED
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("JukePad");
    private static final int LEVELS = 96;
    private static final float QUIET = 0.004f;

    private final BooleanSupplier levelling;
    private volatile Worker worker;

    public LiveAudio(BooleanSupplier levelling) {
        this.levelling = levelling;
    }

    public static boolean isSupported() {
        return WindowsLoopback.isSupported();
    }

    public synchronized void start(LiveSource source) {
        stop();
        if (isSupported()) {
            worker = new Worker(source);
            worker.start();
        }
    }

    public synchronized void stop() {
        Worker running = worker;
        worker = null;
        if (running != null) {
            running.running = false;
            running.interrupt();
        }
    }

    public boolean isOn() {
        return worker != null;
    }

    public State state() {
        Worker running = worker;
        if (running == null) {
            return State.OFF;
        }
        if (running.failed) {
            return State.FAILED;
        }
        if (running.targets.isEmpty()) {
            return State.WAITING;
        }
        return System.nanoTime() - running.lastSound < 1_500_000_000L ? State.PLAYING : State.SILENT;
    }

    /** "Artist - Song" while Spotify plays, otherwise empty. */
    public String song() {
        Worker running = worker;
        return running == null ? "" : running.song;
    }

    /** The loudness of the last two seconds from 0 to 1, oldest first. */
    public float[] levels() {
        Worker running = worker;
        float[] out = new float[LEVELS];
        if (running != null) {
            int at = running.levelAt;
            for (int i = 0; i < LEVELS; i++) {
                out[i] = running.levels[(at + i) % LEVELS];
            }
        }
        return out;
    }

    /** Called by the voice chat for every block, also while muted, so no old audio piles up. */
    public boolean mixInto(int[] block, float volume) {
        Worker running = worker;
        if (running == null) {
            return false;
        }
        boolean mixed = false;
        for (SampleRing ring : running.rings) {
            mixed |= ring.mixInto(block, volume);
        }
        return mixed;
    }

    private final class Worker extends Thread {

        private final LiveSource source;
        private final Map<LiveSource.Target, Capture> captures = new HashMap<>();
        private final float[] levels = new float[LEVELS];
        private volatile int levelAt;
        private volatile boolean running = true;
        private volatile boolean failed;
        private volatile long lastSound = System.nanoTime() - 10_000_000_000L;
        private volatile String song = "";
        private volatile List<LiveSource.Target> targets = List.of();
        private volatile List<SampleRing> rings = List.of();
        private float levelPeak;
        private int levelSamples;

        private Worker(LiveSource source) {
            super("jukepad-live");
            this.source = source;
            setDaemon(true);
        }

        @Override
        public void run() {
            Thread scout = new Thread(this::lookForPrograms, "jukepad-live-scan");
            scout.setDaemon(true);
            scout.start();
            float[] buffer = new float[48_000];
            try {
                while (running) {
                    openAndClose();
                    for (Iterator<Capture> it = captures.values().iterator(); it.hasNext(); ) {
                        Capture capture = it.next();
                        try {
                            capture.pump(buffer);
                        } catch (IOException exception) {
                            // Happens when the sound card changes; the next round opens it again.
                            LOGGER.info("Capture ended: {}", exception.getMessage());
                            capture.loopback.close();
                            it.remove();
                            publish();
                            Thread.sleep(500);
                        }
                    }
                    Thread.sleep(5);
                }
            } catch (InterruptedException ignored) {
                // Stopped.
            } catch (IOException | RuntimeException | LinkageError exception) {
                LOGGER.error("Could not capture the audio of this computer", exception);
                failed = true;
            } finally {
                scout.interrupt();
                captures.values().forEach(capture -> capture.loopback.close());
                captures.clear();
                publish();
            }
        }

        private void openAndClose() throws IOException {
            List<LiveSource.Target> wanted = targets;
            boolean changed = false;
            for (Iterator<Map.Entry<LiveSource.Target, Capture>> it = captures.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<LiveSource.Target, Capture> entry = it.next();
                if (!wanted.contains(entry.getKey())) {
                    entry.getValue().loopback.close();
                    it.remove();
                    changed = true;
                }
            }
            for (LiveSource.Target target : wanted) {
                if (!captures.containsKey(target)) {
                    captures.put(target, new Capture(new WindowsLoopback(target.pid(), target.exclude())));
                    changed = true;
                }
            }
            if (changed) {
                publish();
            }
        }

        private void publish() {
            rings = captures.values().stream().map(capture -> capture.ring).toList();
        }

        private void lookForPrograms() {
            try {
                WindowTitles titles = source == LiveSource.SPOTIFY ? new WindowTitles() : null;
                while (running) {
                    boolean alive = !targets.isEmpty() && targets.stream()
                            .allMatch(target -> ProcessHandle.of(target.pid()).filter(ProcessHandle::isAlive).isPresent());
                    if (!alive || source == LiveSource.BROWSER) {
                        targets = source.findTargets();
                    }
                    if (titles != null) {
                        song = targets.isEmpty() ? "" : titles.song(targets.getFirst().pid()).orElse("");
                    }
                    Thread.sleep(source == LiveSource.BROWSER ? 4000 : 1000);
                }
            } catch (InterruptedException ignored) {
                // Stopped.
            }
        }

        private void meter(float[] samples, int count) {
            for (int i = 0; i < count; i++) {
                levelPeak = Math.max(levelPeak, Math.abs(samples[i]));
                if (++levelSamples == 1000) {
                    levels[levelAt] = levelPeak;
                    levelAt = (levelAt + 1) % LEVELS;
                    if (levelPeak > QUIET) {
                        lastSound = System.nanoTime();
                    }
                    levelPeak = 0;
                    levelSamples = 0;
                }
            }
        }

        private final class Capture {
            private final WindowsLoopback loopback;
            private final SampleRing ring = new SampleRing();
            private final Leveler leveler = new Leveler();

            private Capture(WindowsLoopback loopback) {
                this.loopback = loopback;
            }

            private void pump(float[] buffer) throws IOException {
                int count = loopback.read(buffer);
                if (count > 0) {
                    leveler.process(buffer, count, levelling.getAsBoolean());
                    meter(buffer, count);
                    ring.write(buffer, count);
                }
            }
        }
    }
}
