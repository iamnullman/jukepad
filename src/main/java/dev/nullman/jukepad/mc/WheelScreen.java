package dev.nullman.jukepad.mc;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nullman.jukepad.JukePad;
import dev.nullman.jukepad.compat.BaseScreen;
import dev.nullman.jukepad.ui.WheelView;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Open for as long as its key is held. The player keeps walking meanwhile. */
public final class WheelScreen extends BaseScreen {

    private final KeyMapping key;
    private final WheelView wheel = new WheelView(JukePad.core());

    public WheelScreen(KeyMapping key) {
        super(Component.translatable("key.jukepad.wheel"));
        this.key = key;
    }

    @Override
    protected void drawBackdrop(GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, width, height, 0x40000000);
    }

    @Override
    protected void draw(GuiGraphicsExtractor graphics) {
        GameDevice.draw(graphics, (paint, w, h) -> wheel.draw(paint, w, h, Mouse.x(), Mouse.y()));
    }

    @Override
    public void tick() {
        var options = minecraft.options;
        for (KeyMapping move : List.of(options.keyUp, options.keyDown, options.keyLeft, options.keyRight, options.keyJump, options.keySprint, options.keyShift)) {
            InputConstants.Key bound = KeyMappingHelper.getBoundKeyOf(move);
            if (bound.getType() == InputConstants.Type.KEYBOARD) {
                move.setDown(InputConstants.isKeyDown(bound.getValue()));
            }
        }
    }

    private void choose() {
        var window = minecraft.getWindow();
        wheel.choose(Mouse.scale(), window.getWidth(), window.getHeight(), Mouse.x(), Mouse.y());
        onClose();
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (key.matches(event)) {
            choose();
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (key.matchesMouse(event)) {
            choose();
        }
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            var window = minecraft.getWindow();
            if (!wheel.click(Mouse.scale(), window.getWidth(), window.getHeight(), Mouse.x(), Mouse.y())) {
                choose();
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        wheel.scroll(vertical);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
