package dev.nullman.jukepad.download;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

public final class FileNames {

    private static final int LONGEST = 80;
    private static final Pattern FORBIDDEN = Pattern.compile("[\\\\/:*?\"<>|\\p{Cntrl}]+");
    private static final Pattern RESERVED = Pattern.compile("(?i)(con|prn|aux|nul|com\\d|lpt\\d)(\\..*)?");

    private FileNames() {
    }

    /** A name every system accepts. */
    static String clean(String title) {
        String name = FORBIDDEN.matcher(title).replaceAll(" ").replaceAll("\\s+", " ").strip();
        if (name.codePointCount(0, name.length()) > LONGEST) {
            name = name.substring(0, name.offsetByCodePoints(0, LONGEST));
        }
        name = name.replaceAll("^[. ]+|[. ]+$", "");
        if (name.isEmpty() || RESERVED.matcher(name).matches()) {
            name = ("sound " + name).strip();
        }
        return name;
    }

    /** Never the name of a file that is already there. */
    public static Path free(Path folder, String name, String extension) {
        Path file = folder.resolve(name + extension);
        for (int number = 2; Files.exists(file); number++) {
            file = folder.resolve(name + " (" + number + ")" + extension);
        }
        return file;
    }
}
