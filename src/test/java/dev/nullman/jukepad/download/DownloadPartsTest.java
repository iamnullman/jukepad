package dev.nullman.jukepad.download;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DownloadPartsTest {

    @Test
    void understandsWhatWasTyped() {
        String id = "4uLU6hMCjMI75M1A2tKUQC";
        Optional<Request> track = Optional.of(new Request.SpotifyTrack(id));
        assertEquals(track, Request.parse("https://open.spotify.com/track/" + id + "?si=abc"));
        assertEquals(track, Request.parse(" https://open.spotify.com/intl-tr/track/" + id));
        assertEquals(track, Request.parse("spotify:track:" + id));
        assertEquals(Optional.of(new Request.Collection()), Request.parse("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M"));
        assertEquals(Optional.of(new Request.Link("https://youtu.be/jNQXAC9IVRw")), Request.parse("youtu.be/jNQXAC9IVRw"));
        assertEquals(Optional.of(new Request.Link("https://www.youtube.com/watch?v=jNQXAC9IVRw")), Request.parse("https://www.youtube.com/watch?v=jNQXAC9IVRw"));
        assertEquals(Optional.of(new Request.Search("tarkan şımarık")), Request.parse("tarkan şımarık"));
        assertEquals(Optional.of(new Request.Search("--exec calc")), Request.parse("--exec calc"));
        assertEquals(Optional.empty(), Request.parse("   "));
        assertEquals(Optional.empty(), Request.parse("https://"));
    }

    @Test
    void listsNeverTurnIntoManyDownloads() {
        Optional<Request> song = Optional.of(new Request.Link("https://www.youtube.com/watch?v=AQ_2zO55nZ0"));
        assertEquals(song, Request.parse("https://youtube.com/playlist?list=RDAQ_2zO55nZ0&playnext=1&si=D0"));
        assertEquals(song, Request.parse("music.youtube.com/playlist?list=RDAMVMAQ_2zO55nZ0"));
        assertEquals(song, Request.parse("https://www.youtube.com/playlist?playnext=1&list=RDMMAQ_2zO55nZ0"));
        assertEquals(Optional.of(new Request.Collection()), Request.parse("https://www.youtube.com/playlist?list=PLFgquLnL59alCl_2TQvOiD5Vgm1hCaGSI"));
    }

    @Test
    void explainsWhatWentWrong() {
        assertEquals("jukepad.problem.limited", Downloads.explain("ERROR: [youtube] a: Video unavailable. The current session has been rate-limited by YouTube", true).key());
        assertEquals("jukepad.problem.limited", Downloads.explain("ERROR: [youtube] a: Sign in to confirm you're not a bot", true).key());
        assertEquals("jukepad.problem.gone", Downloads.explain("ERROR: [youtube] a: Video unavailable", true).key());
    }

    @Test
    void readsTheSpotifyPage() {
        String page = "<html><script id=\"__NEXT_DATA__\" type=\"application/json\">{\"props\":{\"pageProps\":{\"state\":{\"data\":{\"entity\":"
                + "{\"name\":\"Şarkı\",\"artists\":[{\"name\":\"Bir\"},{\"name\":\"İki\"}],\"duration\":213560}}}}}}</script></html>";
        SpotifyPage.Song song = SpotifyPage.parse(page);
        assertEquals("Bir, İki - Şarkı", song.title());
        assertEquals(213, song.seconds());
    }

    @Test
    void fileNamesWorkOnEverySystem() {
        assertEquals("AC DC Şarkı (Live)", FileNames.clean("AC/DC: Şarkı? (Live)"));
        assertEquals("sound CON", FileNames.clean("CON"));
        assertEquals("sound", FileNames.clean("???"));
        assertEquals("etc passwd", FileNames.clean("../../etc/passwd").strip());
        assertTrue(FileNames.clean("ş".repeat(300)).length() <= 80);
    }

    @Test
    void neverOverwrites(@TempDir Path folder) throws Exception {
        Files.createFile(folder.resolve("a.mp3"));
        assertEquals("a (2).mp3", FileNames.free(folder, "a", ".mp3").getFileName().toString());
    }

    @Test
    void knowsPacketLengths() {
        assertEquals(960, WebmOpus.samples(new byte[]{(byte) 0xFC}));
        assertEquals(960, WebmOpus.samples(new byte[]{(byte) (31 << 3)}));
        assertEquals(1920, WebmOpus.samples(new byte[]{(byte) (31 << 3 | 1)}));
        assertEquals(2880, WebmOpus.samples(new byte[]{(byte) (31 << 3 | 3), 3}));
    }
}
