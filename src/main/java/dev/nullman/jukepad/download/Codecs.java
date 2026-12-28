package dev.nullman.jukepad.download;

import java.io.IOException;
import java.io.OutputStream;
import java.util.function.Function;

/** The audio tools the voice chat brings along. */
public interface Codecs {

    /** Decodes packets to mono 48 kHz. The function is used by one thread. Null when it is not available. */
    Function<byte[], short[]> openOpus();

    interface Writer {
        void write(short[] samples) throws IOException;

        void close() throws IOException;
    }

    /** Writes mono 48 kHz as mp3. Null when it is not available. */
    Writer openMp3(OutputStream out);
}
