package dev.nullman.jukepad.download;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Reads name, artists and length of a song from Spotify's public player page. The audio there is protected. */
final class SpotifyPage {

    record Song(String artists, String name, int seconds) {

        String title() {
            return artists.isEmpty() ? name : artists + " - " + name;
        }
    }

    private static final String START = "<script id=\"__NEXT_DATA__\" type=\"application/json\">";

    private SpotifyPage() {
    }

    static Song load(String id) throws Problem {
        try {
            return parse(Web.get("https://open.spotify.com/embed/track/" + id,
                    (in, length) -> new String(in.readNBytes(4_000_000), StandardCharsets.UTF_8)));
        } catch (IOException | RuntimeException exception) {
            throw new Problem("jukepad.problem.spotify", exception.toString(), exception);
        }
    }

    static Song parse(String page) {
        int start = page.indexOf(START) + START.length();
        String json = page.substring(start, page.indexOf("</script>", start));
        JsonObject song = JsonParser.parseString(json).getAsJsonObject()
                .getAsJsonObject("props").getAsJsonObject("pageProps").getAsJsonObject("state")
                .getAsJsonObject("data").getAsJsonObject("entity");
        List<String> artists = new ArrayList<>();
        for (JsonElement artist : song.getAsJsonArray("artists")) {
            artists.add(artist.getAsJsonObject().get("name").getAsString());
        }
        return new Song(String.join(", ", artists), song.get("name").getAsString(), (int) (song.get("duration").getAsLong() / 1000));
    }
}
