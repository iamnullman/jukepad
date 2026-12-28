package dev.nullman.jukepad.audio;

import java.util.Arrays;

/** A sound in memory. One thread fills it while others already play it. */
public final class Clip {

    private static final int CHUNK = 48_000;

    private volatile short[][] chunks = new short[8][];
    private volatile int length;
    private volatile boolean complete;
    private volatile boolean failed;

    void append(short[] samples) {
        int written = length;
        int from = 0;
        while (from < samples.length) {
            int chunk = written / CHUNK;
            if (chunk == chunks.length) {
                chunks = Arrays.copyOf(chunks, chunk * 2);
            }
            if (chunks[chunk] == null) {
                chunks[chunk] = new short[CHUNK];
            }
            int at = written % CHUNK;
            int count = Math.min(CHUNK - at, samples.length - from);
            System.arraycopy(samples, from, chunks[chunk], at, count);
            from += count;
            written += count;
        }
        length = written;
    }

    /** Uses the audio of a clip that is already read. */
    void shareWith(Clip other) {
        chunks = other.chunks;
        length = other.length;
        complete = true;
    }

    void complete() {
        complete = true;
    }

    void fail() {
        failed = true;
        complete = true;
    }

    public boolean isComplete() {
        return complete;
    }

    public boolean isFailed() {
        return failed;
    }

    public int length() {
        return length;
    }

    /** Adds samples to the block and returns how many there were. */
    int mixInto(int position, int[] block, int offset, float volume) {
        int count = Math.min(block.length - offset, length - position);
        short[][] current = chunks;
        for (int i = 0; i < count; i++) {
            int at = position + i;
            block[offset + i] += Math.round(current[at / CHUNK][at % CHUNK] * volume);
        }
        return Math.max(0, count);
    }
}
