package dev.nullman.jukepad.audio;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

public final class TestAudio {

    private TestAudio() {
    }

    /** A constant tone; with frequency 0 every sample has the value of the volume. */
    public static Path wav(Path file, int rate, int channels, double seconds, double frequency, int volume) throws IOException {
        int count = (int) Math.round(rate * seconds);
        byte[] data = new byte[count * channels * 2];
        for (int i = 0; i < count; i++) {
            int value = frequency == 0 ? volume : (int) Math.round(volume * Math.sin(2 * Math.PI * frequency * i / rate));
            for (int c = 0; c < channels; c++) {
                data[(i * channels + c) * 2] = (byte) value;
                data[(i * channels + c) * 2 + 1] = (byte) (value >> 8);
            }
        }
        AudioFormat format = new AudioFormat(rate, 16, channels, true, false);
        AudioSystem.write(new AudioInputStream(new ByteArrayInputStream(data), format, count), AudioFileFormat.Type.WAVE, file.toFile());
        return file;
    }

    /** Bursts of noise with pauses, so that its outline looks like a real sound. */
    public static Path speechLike(Path file, double seconds, int seed) throws IOException {
        java.util.Random random = new java.util.Random(seed);
        int count = (int) (48_000 * seconds);
        byte[] data = new byte[count * 2];
        double level = 0;
        double wanted = 1;
        for (int i = 0; i < count; i++) {
            if (i % 3600 == 0) {
                wanted = random.nextInt(4) == 0 ? 0.03 : 0.2 + random.nextDouble() * 0.8;
            }
            level += (wanted - level) * 0.0006;
            int value = (int) (level * 20_000 * (random.nextDouble() * 2 - 1));
            data[i * 2] = (byte) value;
            data[i * 2 + 1] = (byte) (value >> 8);
        }
        AudioFormat format = new AudioFormat(48_000, 16, 1, true, false);
        AudioSystem.write(new AudioInputStream(new ByteArrayInputStream(data), format, count), AudioFileFormat.Type.WAVE, file.toFile());
        return file;
    }
}
