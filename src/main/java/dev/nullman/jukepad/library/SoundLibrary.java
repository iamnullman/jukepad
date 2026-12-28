package dev.nullman.jukepad.library;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Collator;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

import dev.nullman.jukepad.audio.AudioFiles;
import dev.nullman.jukepad.audio.Shape;
import dev.nullman.jukepad.config.JsonFile;
import dev.nullman.jukepad.download.FileNames;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The files in the sounds folder. Looks at the disk on its own thread only. */
public final class SoundLibrary {

    private static final Logger LOGGER = LoggerFactory.getLogger("JukePad");

    static final class SavedShapes {
        Map<String, SavedShape> shapes = new HashMap<>();
    }

    static final class SavedShape {
        long size;
        long modified;
        float seconds;
        String bars = "";
    }

    private final Path folder;
    private final JsonFile<SavedShapes> shapeFile;
    private final Map<String, Shape> shapes = new ConcurrentHashMap<>();
    private final Map<String, Sound> shapedFrom = new HashMap<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "jukepad-library");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });
    private volatile List<Sound> sounds = List.of();
    private volatile boolean scanned;
    private volatile Runnable onChange = () -> { };
    private boolean shapesLoaded;

    public SoundLibrary(Path folder, Path shapeFile) {
        this.folder = folder;
        this.shapeFile = new JsonFile<>(shapeFile, SavedShapes.class, SavedShapes::new);
    }

    /** Called on the library's thread whenever sounds were added or removed. */
    public void onChange(Runnable listener) {
        onChange = listener;
    }

    public Path folder() {
        return folder;
    }

    public List<Sound> sounds() {
        return sounds;
    }

    /** False until the folder has been looked at for the first time. */
    public boolean isScanned() {
        return scanned;
    }

    public Optional<Sound> find(String id) {
        return sounds.stream().filter(sound -> sound.id().equals(id)).findFirst();
    }

    /** Null while it is not known yet. */
    public Shape shape(String id) {
        return shapes.get(id);
    }

    public void refresh() {
        worker.execute(this::scan);
    }

    /** Copies files into the folder. */
    public void add(List<Path> files) {
        worker.execute(() -> {
            for (Path file : files) {
                String name = file.getFileName().toString();
                int dot = name.lastIndexOf('.');
                try {
                    if (!folder.toAbsolutePath().equals(file.toAbsolutePath().getParent())) {
                        Files.copy(file, FileNames.free(folder, name.substring(0, dot), name.substring(dot)));
                    }
                } catch (IOException exception) {
                    LOGGER.error("Could not copy {}", file, exception);
                }
            }
            scan();
        });
    }

    public void delete(Sound sound) {
        worker.execute(() -> {
            try {
                Files.deleteIfExists(sound.file());
            } catch (IOException exception) {
                LOGGER.error("Could not delete {}", sound.file(), exception);
            }
            scan();
        });
    }

    private void scan() {
        List<Sound> found;
        try {
            Files.createDirectories(folder);
            try (Stream<Path> files = Files.list(folder)) {
                Collator order = Collator.getInstance(Locale.of("tr"));
                found = files.filter(AudioFiles::isSupported)
                        .map(SoundLibrary::read)
                        .flatMap(Optional::stream)
                        .sorted(Comparator.comparing(Sound::title, order))
                        .toList();
            }
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Could not read the sounds folder {}", folder, exception);
            return;
        }
        boolean changed = !scanned || !found.equals(sounds);
        sounds = found;
        scanned = true;
        if (changed) {
            onChange.run();
        }
        findShapes(found);
    }

    private static Optional<Sound> read(Path file) {
        try {
            if (!Files.isRegularFile(file)) {
                return Optional.empty();
            }
            return Optional.of(new Sound(file.getFileName().toString(), file, Files.size(file), Files.getLastModifiedTime(file).toMillis()));
        } catch (IOException exception) {
            return Optional.empty();
        }
    }

    private void findShapes(List<Sound> found) {
        if (!shapesLoaded) {
            shapesLoaded = true;
            loadShapes(found);
        }
        boolean changed = shapes.keySet().retainAll(found.stream().map(Sound::id).toList());
        for (Sound sound : found) {
            if (sound.equals(shapedFrom.get(sound.id()))) {
                continue;
            }
            shapedFrom.put(sound.id(), sound);
            try {
                shapes.put(sound.id(), Shape.of(sound.file()));
                changed = true;
            } catch (IOException | RuntimeException exception) {
                shapes.remove(sound.id());
                LOGGER.warn("Could not read {}: {}", sound.id(), exception.toString());
            }
        }
        if (changed) {
            saveShapes();
        }
    }

    private void loadShapes(List<Sound> found) {
        SavedShapes saved = shapeFile.load();
        if (saved.shapes == null) {
            return;
        }
        for (Sound sound : found) {
            SavedShape shape = saved.shapes.get(sound.id());
            if (shape == null || shape.size != sound.size() || shape.modified != sound.modified()) {
                continue;
            }
            try {
                byte[] bars = Base64.getDecoder().decode(shape.bars);
                if (bars.length == Shape.BARS) {
                    shapes.put(sound.id(), new Shape(shape.seconds, bars));
                    shapedFrom.put(sound.id(), sound);
                }
            } catch (RuntimeException ignored) {
                // Read again from the sound.
            }
        }
    }

    private void saveShapes() {
        SavedShapes saved = new SavedShapes();
        shapes.forEach((id, shape) -> {
            Sound sound = shapedFrom.get(id);
            SavedShape out = new SavedShape();
            out.size = sound.size();
            out.modified = sound.modified();
            out.seconds = shape.seconds();
            out.bars = Base64.getEncoder().encodeToString(shape.bars());
            saved.shapes.put(id, out);
        });
        shapeFile.save(saved);
    }
}
