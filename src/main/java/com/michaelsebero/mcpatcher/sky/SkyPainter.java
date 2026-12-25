package com.michaelsebero.mcpatcher.sky;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

import java.nio.FloatBuffer;
import java.util.function.IntConsumer;

/** Draws the shapes sky layers are made of, with the camera at the origin. */
final class SkyPainter {

    private static final double SIZE = 100.0;
    private static final ResourceLocation END_SKY = new ResourceLocation("textures/environment/end_sky.png");
    private static final FloatBuffer BLEND_COLOR = GLAllocation.createDirectFloatBuffer(4);

    enum Blend {
        ALPHA, ADD, SUBTRACT, MULTIPLY, DODGE, BURN, SCREEN, OVERLAY, REPLACE
    }

    private SkyPainter() {
    }

    static void setup(Blend blend, float brightness, float red, float green, float blue) {
        GlStateManager.enableTexture2D();
        if (blend == Blend.REPLACE) {
            GlStateManager.enableAlpha();
            GlStateManager.disableBlend();
            GlStateManager.color(red, green, blue, brightness);
            return;
        }
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        float alpha = 1.0F;
        switch (blend) {
            case ALPHA:
                GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                GlStateManager.color(red, green, blue, brightness);
                return;
            case ADD:
                GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
                GlStateManager.color(red, green, blue, brightness);
                return;
            case SUBTRACT:
                GlStateManager.blendFunc(GL11.GL_ONE_MINUS_DST_COLOR, GL11.GL_ZERO);
                break;
            case MULTIPLY:
                GlStateManager.blendFunc(GL11.GL_DST_COLOR, GL11.GL_ONE_MINUS_SRC_ALPHA);
                alpha = brightness;
                break;
            case DODGE:
                GlStateManager.blendFunc(GL11.GL_ONE, GL11.GL_ONE);
                break;
            case BURN:
                GlStateManager.blendFunc(GL11.GL_ZERO, GL11.GL_ONE_MINUS_SRC_COLOR);
                break;
            case SCREEN:
                GlStateManager.blendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_COLOR);
                break;
            case OVERLAY:
                GlStateManager.blendFunc(GL11.GL_DST_COLOR, GL11.GL_SRC_COLOR);
                break;
            default:
                break;
        }
        GlStateManager.color(red * brightness, green * brightness, blue * brightness, alpha);
    }

    static void solidBox() {
        GlStateManager.disableTexture2D();
        box(face -> {
            BufferBuilder buffer = Tessellator.getInstance().getBuffer();
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
            buffer.pos(-SIZE, -SIZE, -SIZE).endVertex();
            buffer.pos(-SIZE, -SIZE, SIZE).endVertex();
            buffer.pos(SIZE, -SIZE, SIZE).endVertex();
            buffer.pos(SIZE, -SIZE, -SIZE).endVertex();
            Tessellator.getInstance().draw();
        });
        GlStateManager.enableTexture2D();
    }

    static void endBox() {
        Minecraft.getMinecraft().getTextureManager().bindTexture(END_SKY);
        box(face -> quad(-SIZE, -SIZE, SIZE, SIZE, 0.0, 0.0, 16.0, 16.0));
    }

    static void texturedBox(ResourceLocation texture, SkyRegion region, SpriteSheet sheet, double millis) {
        TextureManager textures = Minecraft.getMinecraft().getTextureManager();
        textures.bindTexture(texture);
        SpriteSheet.Position position = sheet.at(millis);
        if (position.blend <= 0.0F) {
            box(face -> {
                SkyRegion.Patch p = region.onFace(face);
                if (p != null) {
                    int f = position.frame;
                    quad(edge(p.x0), edge(p.y0), edge(p.x1), edge(p.y1),
                            sheet.u(f, p.s0), sheet.v(f, p.t0), sheet.u(f, p.s1), sheet.v(f, p.t1));
                }
            });
            return;
        }
        beginFrameBlend(textures.getTexture(texture).getGlTextureId(), position.blend);
        box(face -> {
            SkyRegion.Patch p = region.onFace(face);
            if (p != null) {
                GL11.glBegin(GL11.GL_QUADS);
                blendedVertex(sheet, position, p.x0, p.y0, p.s0, p.t0);
                blendedVertex(sheet, position, p.x0, p.y1, p.s0, p.t1);
                blendedVertex(sheet, position, p.x1, p.y1, p.s1, p.t1);
                blendedVertex(sheet, position, p.x1, p.y0, p.s1, p.t0);
                GL11.glEnd();
            }
        });
        endFrameBlend();
    }

    static void sun(ResourceLocation texture) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        quadAt(SIZE, 30.0, -30.0, -30.0, 30.0, 1.0, 0.0, 0.0, 1.0);
    }

    static void moon(ResourceLocation texture, int phase) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        double u = phase % 4 / 4.0;
        double v = phase / 4 % 2 / 2.0;
        quadAt(-SIZE, 20.0, 20.0, -20.0, -20.0, u, v + 0.5, u + 0.25, v);
    }

    /** Calls {@code face} for each side of the 3x2 layout, rotated so the side is at the bottom. */
    private static void box(IntConsumer face) {
        GlStateManager.pushMatrix();
        GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate(-90.0F, 0.0F, 0.0F, 1.0F);
        face.accept(4);
        GlStateManager.pushMatrix();
        GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F);
        face.accept(1);
        GlStateManager.popMatrix();
        GlStateManager.pushMatrix();
        GlStateManager.rotate(-90.0F, 1.0F, 0.0F, 0.0F);
        face.accept(0);
        GlStateManager.popMatrix();
        GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
        face.accept(5);
        GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
        face.accept(2);
        GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
        face.accept(3);
        GlStateManager.popMatrix();
    }

    private static double edge(double position) {
        return (position * 2.0 - 1.0) * SIZE;
    }

    private static void quad(double x0, double z0, double x1, double z1, double u0, double v0, double u1, double v1) {
        quadAt(-SIZE, x0, z0, x1, z1, u0, v0, u1, v1);
    }

    private static void quadAt(double y, double x0, double z0, double x1, double z1,
                               double u0, double v0, double u1, double v1) {
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buffer.pos(x0, y, z0).tex(u0, v0).endVertex();
        buffer.pos(x0, y, z1).tex(u0, v1).endVertex();
        buffer.pos(x1, y, z1).tex(u1, v1).endVertex();
        buffer.pos(x1, y, z0).tex(u1, v0).endVertex();
        Tessellator.getInstance().draw();
    }

    private static void blendedVertex(SpriteSheet sheet, SpriteSheet.Position position,
                                      double x, double y, double s, double t) {
        GL13.glMultiTexCoord2d(GL13.GL_TEXTURE0, sheet.u(position.frame, s), sheet.v(position.frame, t));
        GL13.glMultiTexCoord2d(GL13.GL_TEXTURE1, sheet.u(position.next, s), sheet.v(position.next, t));
        GL11.glVertex3d(edge(x), -SIZE, edge(y));
    }

    /**
     * Sets three texture units up to mix two frames and tint the result. The state is changed
     * behind {@link GlStateManager}'s back and restored in {@link #endFrameBlend}, so its cached
     * values stay true.
     */
    private static void beginFrameBlend(int texture, float blend) {
        GL11.glPushAttrib(GL11.GL_TEXTURE_BIT | GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
        unit(GL13.GL_TEXTURE0, texture);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_REPLACE);

        unit(GL13.GL_TEXTURE1, texture);
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        BLEND_COLOR.clear();
        BLEND_COLOR.put(blend).put(blend).put(blend).put(blend).flip();
        GL11.glTexEnv(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_COLOR, BLEND_COLOR);
        combine(GL13.GL_INTERPOLATE, GL11.GL_TEXTURE, GL13.GL_PREVIOUS);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE2_RGB, GL13.GL_CONSTANT);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND2_RGB, GL11.GL_SRC_ALPHA);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE2_ALPHA, GL13.GL_CONSTANT);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND2_ALPHA, GL11.GL_SRC_ALPHA);

        unit(GL13.GL_TEXTURE2, texture);
        combine(GL11.GL_MODULATE, GL13.GL_PREVIOUS, GL13.GL_PRIMARY_COLOR);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
    }

    private static void unit(int unit, int texture) {
        GL13.glActiveTexture(unit);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
    }

    private static void combine(int mode, int source0, int source1) {
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL13.GL_COMBINE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_RGB, mode);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_RGB, source0);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_RGB, GL11.GL_SRC_COLOR);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE1_RGB, source1);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND1_RGB, GL11.GL_SRC_COLOR);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_ALPHA, mode);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_ALPHA, source0);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_ALPHA, GL11.GL_SRC_ALPHA);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE1_ALPHA, source1);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND1_ALPHA, GL11.GL_SRC_ALPHA);
    }

    private static void endFrameBlend() {
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glPopMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPopAttrib();
    }
}
