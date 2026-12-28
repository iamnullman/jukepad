package dev.nullman.jukepad.ui;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.nullman.jukepad.config.Settings.Language;

/** The sentences of the mod. They have their own language setting, so they do not come from the game. */
public final class Texts {

    private static Language shown = Language.ENGLISH;
    private static Map<String, String> sentences = load(shown);

    private Texts() {
    }

    /** @param game the language of the game, such as tr_tr */
    public static void language(Language wanted, String game) {
        Language next = wanted == Language.GAME ? game.startsWith("tr") ? Language.TURKISH : Language.ENGLISH : wanted;
        if (next != shown) {
            sentences = load(next);
            shown = next;
        }
    }

    static Map<String, String> load(Language language) {
        String file = "/assets/jukepad/lang/" + (language == Language.TURKISH ? "tr_tr" : "en_us") + ".json";
        try (Reader in = new InputStreamReader(Objects.requireNonNull(Texts.class.getResourceAsStream(file), file), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, new TypeToken<Map<String, String>>() { }.getType());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    static String of(String key, Object... values) {
        return full("jukepad." + key, values);
    }

    public static String full(String key, Object... values) {
        String sentence = sentences.get(key);
        return sentence == null ? key : String.format(Locale.ROOT, sentence, values);
    }

    static String percent(double value) {
        return of("percent", Math.round(value * 100));
    }

    static String time(double seconds) {
        int whole = (int) Math.max(0, Math.round(seconds));
        return whole / 60 + ":" + (whole % 60 < 10 ? "0" : "") + whole % 60;
    }
}
