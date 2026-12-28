package dev.nullman.jukepad.library;

import java.nio.file.Path;
import java.util.regex.Pattern;

/** @param id the name of the file, which also names the sound in the settings */
public record Sound(String id, Path file, long size, long modified) {

    /** What video sites add to the name of a song. */
    private static final Pattern EXTRA = Pattern.compile(
            "\\s*[(\\[][^)\\]]*\\b(?:official|video|audio|lyrics?|visuali[sz]er|remaster(?:ed)?|hd|hq|4k|clip|klip)\\b[^)\\]]*[)\\]]",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern EXTRA_AT_END = Pattern.compile(
            "[\\s|-]+official\\s+(?:(?:music|lyrics?|hd|4k)\\s+)*(?:video|audio|visuali[sz]er|clip|klip)\\s*$", Pattern.CASE_INSENSITIVE);

    /** The name of the file, made readable. */
    public String title() {
        int dot = id.lastIndexOf('.');
        String name = dot > 0 ? id.substring(0, dot) : id;
        StringBuilder plain = new StringBuilder();
        // yt-dlp writes characters that file names cannot hold as their wide forms.
        name.codePoints().map(code -> code >= 0xFF01 && code <= 0xFF5E ? code - 0xFEE0 : code == '_' ? ' ' : code).forEach(plain::appendCodePoint);
        String title = EXTRA_AT_END.matcher(EXTRA.matcher(plain).replaceAll("")).replaceAll("").replaceAll("\\s+", " ").strip();
        return title.isEmpty() ? name : title;
    }
}
