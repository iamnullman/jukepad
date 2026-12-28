package dev.nullman.jukepad.live;

/** Bridges the capture clock and the voice-chat clock without letting the delay grow. */
final class SampleRing {

    static final int PREBUFFER = 48 * 40;
    static final int MAX_BUFFERED = 48 * 200;

    private final float[] samples = new float[48 * 1000];
    private int start;
    private int size;
    private boolean ready;

    synchronized void write(float[] data, int length) {
        for (int i = Math.max(0, length - samples.length); i < length; i++) {
            samples[(start + size) % samples.length] = data[i];
            if (size == samples.length) {
                start = (start + 1) % samples.length;
            } else {
                size++;
            }
        }
        if (size > MAX_BUFFERED) {
            drop(size - PREBUFFER);
        }
    }

    /** Adds the next block. Returns false while there is not enough audio yet. */
    synchronized boolean mixInto(int[] block, float volume) {
        if (size < (ready ? block.length : Math.max(PREBUFFER, block.length))) {
            ready = false;
            return false;
        }
        ready = true;
        for (int i = 0; i < block.length; i++) {
            block[i] += (int) (samples[(start + i) % samples.length] * Short.MAX_VALUE * volume);
        }
        drop(block.length);
        return true;
    }

    private void drop(int count) {
        start = (start + count) % samples.length;
        size -= count;
    }
}
