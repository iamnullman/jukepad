package dev.nullman.jukepad.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Supplier;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** One object in one file. A broken file is set aside, and a crash while saving never leaves half a file. */
public final class JsonFile<T> {

    private static final Logger LOGGER = LoggerFactory.getLogger("JukePad");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private final Path file;
    private final Class<T> type;
    private final Supplier<T> defaults;

    public JsonFile(Path file, Class<T> type, Supplier<T> defaults) {
        this.file = file;
        this.type = type;
        this.defaults = defaults;
    }

    public T load() {
        try {
            T value = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), type);
            if (value != null) {
                return value;
            }
            setAside();
        } catch (NoSuchFileException ignored) {
            // First start.
        } catch (JsonParseException exception) {
            LOGGER.warn("{} is not valid, starting with defaults: {}", file, exception.getMessage());
            setAside();
        } catch (IOException exception) {
            LOGGER.error("Could not read {}", file, exception);
            setAside();
        }
        return defaults.get();
    }

    public synchronized boolean save(T value) {
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(temporary, GSON.toJson(value), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException exception) {
            LOGGER.error("Could not save {}", file, exception);
            return false;
        }
    }

    private void setAside() {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        try {
            Files.copy(file, file.resolveSibling(file.getFileName() + "." + time + ".bak"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            LOGGER.error("Could not back up {}", file, exception);
        }
    }
}
