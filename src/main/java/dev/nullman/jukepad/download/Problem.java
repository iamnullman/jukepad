package dev.nullman.jukepad.download;

/** A failure the user can understand; the key names the sentence that explains it. */
final class Problem extends Exception {

    private final String key;

    Problem(String key) {
        this(key, key, null);
    }

    Problem(String key, String details, Throwable cause) {
        super(details, cause);
        this.key = key;
    }

    String key() {
        return key;
    }
}
