package dev.nullman.jukepad.mc;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

import dev.nullman.jukepad.JukePad;
import dev.nullman.jukepad.compat.Pictures;
import dev.nullman.jukepad.compat.Quads;
import dev.nullman.jukepad.ui.Device;
import dev.nullman.jukepad.ui.Paint;
import dev.nullman.jukepad.ui.Panel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** Draws in the game, in real screen pixels whatever the GUI scale is. */
public final class GameDevice implements Device {

    private static final int FONT_HEIGHT = 8;
    private static final Map<String, Identifier> PICTURES = new HashMap<>();

    public interface Drawing {
        void draw(Paint paint, int width, int height);
    }

    private final GuiGraphicsExtractor graphics;
    private final Font font = Minecraft.getInstance().font;

    private GameDevice(GuiGraphicsExtractor graphics) {
        this.graphics = graphics;
    }

    public static void draw(GuiGraphicsExtractor graphics, Drawing drawing) {
        var window = Minecraft.getInstance().getWindow();
        int width = window.getWidth();
        int height = window.getHeight();
        graphics.pose().pushMatrix();
        graphics.pose().scale(1f / window.getGuiScale(), 1f / window.getGuiScale());
        drawing.draw(new Paint(new GameDevice(graphics), Panel.scaleFor(JukePad.core(), width, height)), width, height);
        graphics.pose().popMatrix();
    }

    @Override
    public void draw(String picture, Supplier<Mask> maker, Parts parts, int color) {
        Identifier id = PICTURES.computeIfAbsent(picture, name -> {
            if (maker == null) {
                return Identifier.fromNamespaceAndPath(JukePad.ID, name + ".png");
            }
            Identifier made = Identifier.fromNamespaceAndPath(JukePad.ID, "made/" + name);
            Mask mask = maker.get();
            Pictures.register(made, mask.width(), mask.height(), mask.argb());
            return made;
        });
        Quads.submit(graphics, id, parts.data(), parts.size(), color);
    }

    @Override
    public int otherWidth(String character, int height) {
        return Math.round((float) font.width(character) * height / FONT_HEIGHT);
    }

    @Override
    public void otherText(String character, int x, int y, int height, int color) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale((float) height / FONT_HEIGHT, (float) height / FONT_HEIGHT);
        graphics.text(font, character, 0, 0, color, false);
        graphics.pose().popMatrix();
    }
}
