package io.github.they4kman.ftbquestsweb.icon;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.ftb.mods.ftblibrary.icon.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import com.mojang.blaze3d.platform.Lighting;
import org.lwjgl.opengl.GL11;
import org.joml.Matrix4f;

/** Renders icons into an offscreen framebuffer and reads them back as PNG. Render thread only. */
public final class GlIconRenderer implements IconRenderer<Icon> {
    private TextureTarget target;

    @Override
    public byte[] renderPng(Icon icon, int size) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        if (target == null || target.width != size || target.height != size) {
            if (target != null) {
                target.destroyBuffers();
            }
            target = new TextureTarget(size, size, true, Minecraft.ON_OSX);
            target.setClearColor(0f, 0f, 0f, 0f);
        }

        Matrix4f savedProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting savedSorting = RenderSystem.getVertexSorting();
        PoseStack modelView = RenderSystem.getModelViewStack();
        boolean blendWasOn = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depthWasOn = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        try {
            target.clear(Minecraft.ON_OSX);
            target.bindWrite(true);

            RenderSystem.setProjectionMatrix(
                    new Matrix4f().setOrtho(0f, size, size, 0f, 1000f, 21000f), VertexSorting.ORTHOGRAPHIC_Z);
            modelView.pushPose();
            modelView.setIdentity();
            modelView.translate(0f, 0f, -11000f);
            RenderSystem.applyModelViewMatrix();

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();
            RenderSystem.clear(256, Minecraft.ON_OSX); // GL_DEPTH_BUFFER_BIT

            Lighting.setupFor3DItems();

            GuiGraphics graphics = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
            icon.draw(graphics, 0, 0, size, size);
            graphics.flush();

            try (NativeImage image = new NativeImage(size, size, false)) {
                RenderSystem.bindTexture(target.getColorTextureId());
                image.downloadTexture(0, false);
                image.flipY();
                return image.asByteArray();
            }
        } finally {
            if (blendWasOn) {
                RenderSystem.enableBlend();
            } else {
                RenderSystem.disableBlend();
            }
            if (depthWasOn) {
                RenderSystem.enableDepthTest();
            } else {
                RenderSystem.disableDepthTest();
            }
            Lighting.setupFor3DItems(); // GuiGraphics' default state between item draws
            modelView.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(savedProjection, savedSorting);
            mc.getMainRenderTarget().bindWrite(true);
        }
    }
}
