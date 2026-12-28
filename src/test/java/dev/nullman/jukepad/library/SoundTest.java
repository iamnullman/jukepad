package dev.nullman.jukepad.library;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SoundTest {

    private static String title(String file) {
        return new Sound(file, Path.of("x"), 0, 0).title();
    }

    @Test
    void titlesAreReadable() {
        assertEquals("Rick Astley - Never Gonna Give You Up", title("Rick Astley - Never Gonna Give You Up (Official Video) (4K Remaster).mp3"));
        assertEquals("Song?", title("Song？ [Official Music Video].mp3"));
        assertEquals("manifest - Toz Pembe", title("manifest - Toz Pembe Official Music Video.mp3"));
        assertEquals("Official Video", title("Official Video.mp3"));
        assertEquals("one two three", title("one_two_three.wav"));
        assertEquals("Song (feat. Somebody)", title("Song (feat. Somebody).mp3"));
        assertEquals("Mr. Clipboard", title("Mr. Clipboard.mp3"));
        assertEquals("(Official Audio)", title("(Official Audio).mp3"));
    }
}
