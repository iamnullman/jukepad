package dev.nullman.jukepad.compat;

import java.util.function.Consumer;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public final class Hud {

    private Hud() {
    }

    public static void add(Identifier id, Consumer<GuiGraphicsExtractor> draw) {
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, id, (graphics, delta) -> draw.accept(graphics));
    }
}
