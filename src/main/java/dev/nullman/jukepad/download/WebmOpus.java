package dev.nullman.jukepad.download;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Takes the Opus packets out of a WebM file that holds nothing but one audio track. */
final class WebmOpus {

    private static final int SEGMENT = 0x18538067;
    private static final int CLUSTER = 0x1F43B675;
    private static final int BLOCK_GROUP = 0xA0;
    private static final int BLOCK = 0xA1;
    private static final int SIMPLE_BLOCK = 0xA3;
    private static final int LACING = 0x06;

    private final byte[] data;
    private final List<byte[]> packets = new ArrayList<>();
    private int position;

    private WebmOpus(byte[] data) {
        this.data = data;
    }

    static List<byte[]> packets(byte[] file) throws IOException {
        WebmOpus reader = new WebmOpus(file);
        try {
            reader.readElements(file.length);
        } catch (ArrayIndexOutOfBoundsException exception) {
            throw new IOException("Damaged WebM file", exception);
        }
        if (reader.packets.isEmpty()) {
            throw new IOException("No audio in the WebM file");
        }
        return reader.packets;
    }

    private void readElements(int end) throws IOException {
        while (position < end) {
            int id = (int) readNumber(true);
            long size = readNumber(false);
            // A live recording does not know its sizes in advance; its parts then follow directly.
            long stop = size < 0 ? end : Math.min(end, position + size);
            switch (id) {
                case SEGMENT, CLUSTER, BLOCK_GROUP -> readElements((int) stop);
                case BLOCK, SIMPLE_BLOCK -> readBlock((int) stop);
                default -> {
                    if (size < 0) {
                        throw new IOException("Unknown WebM element without a size");
                    }
                }
            }
            position = (int) stop;
        }
    }

    private void readBlock(int end) throws IOException {
        readNumber(false);
        position += 2;
        int flags = data[position++];
        if ((flags & LACING) != 0) {
            throw new IOException("Laced WebM blocks are not supported");
        }
        packets.add(java.util.Arrays.copyOfRange(data, position, end));
    }

    /** Returns -1 for the special value "unknown size". */
    private long readNumber(boolean keepMarker) throws IOException {
        int first = data[position++] & 0xFF;
        int length = Integer.numberOfLeadingZeros(first) - 23;
        if (length > 8) {
            throw new IOException("Damaged WebM file");
        }
        long value = keepMarker ? first : first & (0xFF >> length);
        boolean unknown = (first & (0xFF >> length)) == 0xFF >> length;
        for (int i = 1; i < length; i++) {
            int next = data[position++] & 0xFF;
            unknown &= next == 0xFF;
            value = value << 8 | next;
        }
        return unknown && !keepMarker ? -1 : value;
    }

    /** How many 48 kHz samples a packet holds, from its first byte (RFC 6716, section 3.1). */
    static int samples(byte[] packet) {
        if (packet.length == 0) {
            return 0;
        }
        int config = (packet[0] & 0xFF) >> 3;
        int frame;
        if (config < 12) {
            frame = new int[]{480, 960, 1920, 2880}[config & 3];
        } else if (config < 16) {
            frame = (config & 1) == 0 ? 480 : 960;
        } else {
            frame = 120 << (config & 3);
        }
        int count = switch (packet[0] & 3) {
            case 0 -> 1;
            case 1, 2 -> 2;
            default -> packet.length > 1 ? packet[1] & 0x3F : 0;
        };
        return frame * count;
    }
}
