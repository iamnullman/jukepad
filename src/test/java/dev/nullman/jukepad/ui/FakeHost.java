package dev.nullman.jukepad.ui;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import dev.nullman.jukepad.Core;

/** Stands in for the game around the menu. */
final class FakeHost implements Panel.Host {

    private final Supplier<Core> core;
    boolean closed;

    FakeHost(Supplier<Core> core) {
        this.core = core;
    }

    @Override
    public String clipboard() {
        return "https://youtu.be/jNQXAC9IVRw";
    }

    @Override
    public void clipboard(String text) {
    }

    @Override
    public void open(Path path) {
    }

    @Override
    public void close() {
        closed = true;
    }

    @Override
    public String keyName(int key) {
        return Map.of(224, "Left Control", 89, "Num 1", 90, "Num 2", 30, "1", 226, "Left Alt").getOrDefault(key, "Key " + key);
    }

    @Override
    public String gameUse(int key) {
        return key == 30 ? "Hotbar Slot 1" : "";
    }

    @Override
    public List<Panel.Shortcuts> shortcuts() {
        return List.of(new Panel.Shortcuts(Texts.full("key.jukepad.menu"), "Y"), new Panel.Shortcuts(Texts.full("key.jukepad.wheel"), "B"),
                new Panel.Shortcuts(Texts.full("key.jukepad.live"), ""), new Panel.Shortcuts(Texts.full("key.jukepad.stop"), ""));
    }

    @Override
    public void languageChanged() {
        Texts.language(core.get().settings().language, "tr_tr");
    }
}
