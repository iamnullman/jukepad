package dev.nullman.jukepad.audio;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.JavaLayerException;
import javazoom.jl.decoder.MP3Decoder;
import javazoom.jl.decoder.OutputBuffer;

/** Reads mp3 and wav files as mono 48 kHz, piece by piece. */
public final class AudioFiles {

    private AudioFiles() {
    }

    public interface Sink {
        /** Returns false to stop reading. */
        boolean accept(short[] samples);
    }

    public static boolean isSupported(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".mp3") || name.endsWith(".wav");
    }

    public static void read(Path file, Sink sink) throws IOException {
        try {
            if (file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".wav")) {
                readWav(file, sink);
            } else {
                readMp3(file, sink);
            }
        } catch (JavaLayerException | UnsupportedAudioFileException | ArrayIndexOutOfBoundsException exception) {
            throw new IOException("Not a readable audio file: " + file.getFileName(), exception);
        }
    }

    private static void readMp3(Path file, Sink sink) throws IOException, JavaLayerException {
        try (InputStream in = new BufferedInputStream(Files.newInputStream(file), 1 << 16)) {
            Bitstream bitstream = new Bitstream(in);
            MP3Decoder decoder = new MP3Decoder();
            Resampler resampler = null;
            int rate = 0;
            int channels = 0;
            boolean any = false;
            OutputBuffer output = null;
            float[] mono = new float[1152];
            Header header;
            while ((header = bitstream.readFrame()) != null) {
                int frameChannels = header.mode() == Header.SINGLE_CHANNEL ? 1 : 2;
                if (output == null || frameChannels != channels) {
                    channels = frameChannels;
                    output = new OutputBuffer(channels, false);
                    decoder.setOutputBuffer(output);
                }
                if (resampler == null || header.getSampleRate() != rate) {
                    rate = header.getSampleRate();
                    resampler = new Resampler(rate);
                }
                try {
                    decoder.decodeFrame(header, bitstream);
                } catch (JavaLayerException | ArrayIndexOutOfBoundsException exception) {
                    // One broken frame is a click, not a reason to refuse the file.
                    output.reset();
                    bitstream.closeFrame();
                    continue;
                }
                bitstream.closeFrame();
                int count = output.reset() / 2 / channels;
                byte[] bytes = output.getBuffer();
                for (int i = 0; i < count; i++) {
                    float sum = 0;
                    for (int c = 0; c < channels; c++) {
                        int at = (i * channels + c) * 2;
                        sum += (short) (bytes[at] & 0xFF | bytes[at + 1] << 8);
                    }
                    mono[i] = sum / channels;
                }
                any = true;
                if (!sink.accept(resampler.process(mono, count))) {
                    return;
                }
            }
            if (!any) {
                throw new IOException("No audio in " + file.getFileName());
            }
            sink.accept(resampler.finish());
        }
    }

    private static void readWav(Path file, Sink sink) throws IOException, UnsupportedAudioFileException {
        try (InputStream raw = new BufferedInputStream(Files.newInputStream(file), 1 << 16);
             AudioInputStream source = AudioSystem.getAudioInputStream(raw)) {
            AudioFormat from = source.getFormat();
            AudioFormat to = new AudioFormat(from.getSampleRate(), 16, from.getChannels(), true, false);
            try (AudioInputStream in = AudioSystem.getAudioInputStream(to, source)) {
                int channels = to.getChannels();
                Resampler resampler = new Resampler(Math.round(to.getSampleRate()));
                byte[] bytes = new byte[4096 * channels * 2];
                float[] mono = new float[4096];
                int length;
                while ((length = in.readNBytes(bytes, 0, bytes.length)) > 0) {
                    int count = length / (channels * 2);
                    for (int i = 0; i < count; i++) {
                        float sum = 0;
                        for (int c = 0; c < channels; c++) {
                            int at = (i * channels + c) * 2;
                            sum += (short) (bytes[at] & 0xFF | bytes[at + 1] << 8);
                        }
                        mono[i] = sum / channels;
                    }
                    if (!sink.accept(resampler.process(mono, count))) {
                        return;
                    }
                }
                sink.accept(resampler.finish());
            } catch (IllegalArgumentException exception) {
                throw new IOException("Unsupported wav format: " + from, exception);
            }
        }
    }
}
