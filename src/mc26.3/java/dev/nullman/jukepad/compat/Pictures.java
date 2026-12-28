package dev.nullman.jukepad.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Pictures made by the mod itself. */
public final class Pictures {

    private Pictures() {
    }

    public static void register(Identifier id, int width, int height, int[] argb) {
        DynamicTexture texture = new DynamicTexture(id::toString, width, height, true);
        for (int i = 0; i < argb.length; i++) {
            texture.getPixels().setPixel(i % width, i / width, argb[i]);
        }
        texture.upload();
        Minecraft.getInstance().getTextureManager().register(id, texture);
    }
}
