package dev.nullman.jukepad.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The drawing methods of a screen differ between game versions. */
public abstract class BaseScreen extends Screen {

    protected BaseScreen(Component title) {
        super(title);
    }

    protected abstract void drawBackdrop(GuiGraphicsExtractor graphics);

    protected abstract void draw(GuiGraphicsExtractor graphics);

    protected final void blur(GuiGraphicsExtractor graphics) {
        extractBlurredBackground(graphics);
    }

    @Override
    public final void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        drawBackdrop(graphics);
    }

    @Override
    public final void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        draw(graphics);
    }
}
