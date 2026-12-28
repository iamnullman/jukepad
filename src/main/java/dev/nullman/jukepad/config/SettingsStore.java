package dev.nullman.jukepad.config;

import java.nio.file.Path;

public final class SettingsStore {

    private final JsonFile<Settings> file;
    private final Settings settings;

    public SettingsStore(Path path) {
        file = new JsonFile<>(path, Settings.class, Settings::new);
        settings = file.load().checked();
    }

    public Settings get() {
        return settings;
    }

    public boolean save() {
        return file.save(settings);
    }
}
