package dev.nullman.jukepad.compat;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/** Pictures made by the mod itself. */
public final class Pictures {

    private Pictures() {
    }

    public static void register(Identifier id, int width, int height, int[] argb) {
        try (NativeImage image = new NativeImage(width, height, true)) {
            for (int i = 0; i < argb.length; i++) {
                image.setPixel(i % width, i / width, argb[i]);
            }
            TextureResources texture = TextureResources.from2dImage(id::toString, image);
            image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture.texture());
            Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
        }
    }
}
