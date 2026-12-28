package dev.nullman.jukepad.mc;

import dev.nullman.jukepad.JukePad;
import dev.nullman.jukepad.ui.Panel;
import net.minecraft.client.Minecraft;

/** The mouse in real screen pixels. */
final class Mouse {

    private Mouse() {
    }

    static double x() {
        Minecraft client = Minecraft.getInstance();
        return client.mouseHandler.getScaledXPos(client.getWindow()) * client.getWindow().getGuiScale();
    }

    static double y() {
        Minecraft client = Minecraft.getInstance();
        return client.mouseHandler.getScaledYPos(client.getWindow()) * client.getWindow().getGuiScale();
    }

    /** Of the menu, not of the game. */
    static double scale() {
        var window = Minecraft.getInstance().getWindow();
        return Panel.scaleFor(JukePad.core(), window.getWidth(), window.getHeight()) / 100.0;
    }
}
