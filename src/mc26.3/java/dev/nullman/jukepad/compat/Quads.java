package dev.nullman.jukepad.compat;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

/** Many parts of one texture as a single element, so a line of text costs the game no more than one rectangle. */
public record Quads(float[] data, int size, int color, Matrix3x2f pose, TextureSetup textureSetup, ScreenRectangle bounds)
        implements GuiElementRenderState {

    /** @param data left, top, right, bottom, then the same corners in the texture from 0 to 1, for every part */
    public static void submit(GuiGraphicsExtractor graphics, Identifier texture, float[] data, int size, int color) {
        Matrix3x2f pose = new Matrix3x2f(graphics.pose());
        float left = Float.MAX_VALUE;
        float top = Float.MAX_VALUE;
        float right = -Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        for (int i = 0; i < size; i += 8) {
            for (int corner = 0; corner < 4; corner++) {
                Vector2f at = pose.transformPosition(data[i + (corner & 1) * 2], data[i + 1 + (corner & 2)], new Vector2f());
                left = Math.min(left, at.x);
                top = Math.min(top, at.y);
                right = Math.max(right, at.x);
                bottom = Math.max(bottom, at.y);
            }
        }
        int x = (int) Math.floor(left + 0.001f);
        int y = (int) Math.floor(top + 0.001f);
        ScreenRectangle bounds = new ScreenRectangle(x, y, (int) Math.ceil(right - 0.001f) - x, (int) Math.ceil(bottom - 0.001f) - y);
        var source = Minecraft.getInstance().getTextureManager().getTexture(texture);
        TextureSetup setup = TextureSetup.singleTexture(source.getTextureView(), source.getSampler());
        graphics.guiRenderState.addGuiElement(new Quads(data, size, color, pose, setup, bounds));
    }

    @Override
    public void buildVertices(VertexConsumer to) {
        for (int i = 0; i < size; i += 8) {
            to.addVertexWith2DPose(pose, data[i], data[i + 1]).setUv(data[i + 4], data[i + 5]).setColor(color);
            to.addVertexWith2DPose(pose, data[i], data[i + 3]).setUv(data[i + 4], data[i + 7]).setColor(color);
            to.addVertexWith2DPose(pose, data[i + 2], data[i + 3]).setUv(data[i + 6], data[i + 7]).setColor(color);
            to.addVertexWith2DPose(pose, data[i + 2], data[i + 1]).setUv(data[i + 6], data[i + 5]).setColor(color);
        }
    }

    @Override
    public RenderPipeline pipeline() {
        return RenderPipelines.GUI_TEXTURED;
    }

    @Override
    public ScreenRectangle scissorArea() {
        return null;
    }
}
