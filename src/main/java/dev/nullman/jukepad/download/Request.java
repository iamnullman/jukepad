package dev.nullman.jukepad.download;

import java.net.URI;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What the user typed into the download box. */
sealed interface Request {

    record Link(String url) implements Request {
    }

    record Search(String words) implements Request {
    }

    record SpotifyTrack(String id) implements Request {
    }

    /** Playlists, albums and artists hold many songs. */
    record Collection() implements Request {
    }

    Pattern SPOTIFY = Pattern.compile("(?:https?://)?open\\.spotify\\.com/(?:intl-[a-z-]+/)?(?:embed/)?([a-z]+)/([A-Za-z0-9]{10,40}).*|spotify:([a-z]+):([A-Za-z0-9]{10,40})");
    Pattern BARE_LINK = Pattern.compile("(?:www\\.|m\\.|music\\.)?[a-z0-9-]+(?:\\.[a-z0-9-]+)*\\.[a-z]{2,}/\\S+", Pattern.CASE_INSENSITIVE);

    Pattern YOUTUBE_LIST = Pattern.compile("https?://(?:www\\.|m\\.|music\\.)?youtube\\.com/playlist\\?(?:.*&)?list=([\\w-]+).*");
    /** An endless list that YouTube makes up around one song and names after it. */
    Pattern YOUTUBE_MIX = Pattern.compile("RD(?:MM|AMVM)?([\\w-]{11})");

    static Optional<Request> parse(String typed) {
        String text = typed.strip();
        if (text.isEmpty()) {
            return Optional.empty();
        }
        Matcher spotify = SPOTIFY.matcher(text);
        if (spotify.matches()) {
            String kind = spotify.group(1) != null ? spotify.group(1) : spotify.group(3);
            String id = spotify.group(2) != null ? spotify.group(2) : spotify.group(4);
            return Optional.of(kind.equals("track") ? new SpotifyTrack(id) : new Collection());
        }
        Matcher list = YOUTUBE_LIST.matcher(text);
        if (list.matches()) {
            Matcher mix = YOUTUBE_MIX.matcher(list.group(1));
            return Optional.of(mix.matches() ? new Link("https://www.youtube.com/watch?v=" + mix.group(1)) : new Collection());
        }
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            try {
                return URI.create(text).getHost() == null ? Optional.empty() : Optional.of(new Link(text));
            } catch (IllegalArgumentException exception) {
                return Optional.empty();
            }
        }
        if (BARE_LINK.matcher(text).matches()) {
            return parse("https://" + text);
        }
        return Optional.of(new Search(text));
    }
}
