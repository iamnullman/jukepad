package dev.nullman.jukepad.mc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.nullman.jukepad.JukePad;
import dev.nullman.jukepad.compat.BaseScreen;
import dev.nullman.jukepad.ui.Panel;
import dev.nullman.jukepad.ui.Shortcut;
import dev.nullman.jukepad.ui.Texts;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.slf4j.LoggerFactory;

public final class PanelScreen extends BaseScreen implements Panel.Host {

    private static final int DIM = 0x73000000;

    private final @Nullable Screen parent;
    private final Panel panel = new Panel(JukePad.core(), this);
    /** The key that opened the menu may still be held; its letter must not land in the search box. */
    private boolean opening = true;

    public PanelScreen(@Nullable Screen parent) {
        super(Component.translatable("key.jukepad.menu"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        // The game only passes typed text on after it was asked to, and stops by itself when the screen changes.
        minecraft.textInputManager().startTextInput(this);
    }

    @Override
    protected void drawBackdrop(GuiGraphicsExtractor graphics) {
        blur(graphics);
        graphics.fill(0, 0, width, height, DIM);
    }

    @Override
    protected void draw(GuiGraphicsExtractor graphics) {
        GameDevice.draw(graphics, (paint, w, h) -> panel.draw(paint, w, h, Mouse.x(), Mouse.y()));
        graphics.requestCursor(switch (panel.pointer()) {
            case ARROW -> CursorTypes.ARROW;
            case HAND -> CursorTypes.POINTING_HAND;
            case TEXT -> CursorTypes.IBEAM;
        });
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT || event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            panel.press(Mouse.x(), Mouse.y(), Mouse.scale(), event.button() == InputConstants.MOUSE_BUTTON_RIGHT);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        panel.drag(Mouse.x(), Mouse.scale());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        panel.release();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        panel.scroll(Mouse.x(), Mouse.y(), Mouse.scale(), vertical);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        Shortcut shortcut = event.isPaste() ? Shortcut.PASTE
                : event.isCopy() ? Shortcut.COPY
                : event.isCut() ? Shortcut.CUT
                : event.isSelectAll() ? Shortcut.SELECT_ALL : Shortcut.NONE;
        return panel.key(event.key(), event.hasShiftDown(), shortcut);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        return panel.keyReleased(event.key());
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        InputConstants.Key menu = KeyMappingHelper.getBoundKeyOf(JukePad.keys().getFirst());
        opening = opening && menu.getType() == InputConstants.Type.KEYBOARD && InputConstants.isKeyDown(menu.getValue());
        return opening || panel.type(event.codepointAsString());
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        JukePad.core().addFiles(files);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void removed() {
        panel.closed();
    }

    // -- what the menu asks for --

    @Override
    public String clipboard() {
        return minecraft.keyboardHandler.getClipboard();
    }

    @Override
    public void clipboard(String text) {
        minecraft.keyboardHandler.setClipboard(text);
    }

    @Override
    public void open(Path folder) {
        try {
            Files.createDirectories(folder);
            Blaze3D.openPath(folder);
        } catch (IOException exception) {
            LoggerFactory.getLogger("JukePad").error("Could not open {}", folder, exception);
        }
    }

    @Override
    public void close() {
        onClose();
    }

    @Override
    public String keyName(int key) {
        InputConstants.Key found = InputConstants.Type.KEYBOARD.getOrCreate(key);
        // The number keys and the keypad would otherwise have the same names.
        boolean keypad = found.getName().contains("keypad");
        return (keypad ? Component.translatable(found.getName()) : found.getDisplayName()).getString();
    }

    @Override
    public String gameUse(int key) {
        String name = InputConstants.Type.KEYBOARD.getOrCreate(key).getName();
        return Arrays.stream(minecraft.options.keyMappings)
                .filter(mapping -> mapping.saveString().equals(name))
                .findFirst()
                .map(mapping -> Component.translatable(mapping.getName()).getString())
                .orElse("");
    }

    @Override
    public List<Panel.Shortcuts> shortcuts() {
        return JukePad.keys().stream()
                .map(mapping -> new Panel.Shortcuts(Texts.full(mapping.getName()), mapping.isUnbound() ? "" : mapping.getTranslatedKeyMessage().getString()))
                .toList();
    }

    @Override
    public void languageChanged() {
        JukePad.updateLanguage();
    }
}
