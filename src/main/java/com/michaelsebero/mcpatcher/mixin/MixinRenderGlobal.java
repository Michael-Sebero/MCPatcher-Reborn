package com.michaelsebero.mcpatcher.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.michaelsebero.mcpatcher.sky.CustomSky;
import com.michaelsebero.mcpatcher.sky.StarRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.vertex.VertexBuffer;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom sky layers, and the changes they make to the vanilla sun, moon, stars, sunset and void plane. */
@Mixin(RenderGlobal.class)
public abstract class MixinRenderGlobal implements StarRenderer {

    @Shadow
    @Final
    private Minecraft mc;
    @Shadow
    private WorldClient world;
    @Shadow
    private boolean vboEnabled;
    @Shadow
    private VertexBuffer starVBO;
    @Shadow
    private int starGLCallList;

    @Override
    public void mcpatcher$drawStars() {
        if (vboEnabled) {
            starVBO.bindBuffer();
            GlStateManager.glEnableClientState(GL11.GL_VERTEX_ARRAY);
            GlStateManager.glVertexPointer(3, GL11.GL_FLOAT, 12, 0);
            starVBO.drawArrays(GL11.GL_QUADS);
            starVBO.unbindBuffer();
            GlStateManager.glDisableClientState(GL11.GL_VERTEX_ARRAY);
        } else {
            GlStateManager.callList(starGLCallList);
        }
    }

    /** After vanilla's quarter turn and before the turn to the sun's position. */
    @Inject(method = "renderSky(FI)V", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/client/multiplayer/WorldClient;getCelestialAngle(F)F"))
    private void mcpatcher$layers(float partialTicks, int pass, CallbackInfo ci) {
        CustomSky.render(world, partialTicks);
    }

    /** The End, and dimensions like the Nether where vanilla draws no sky at all. */
    @Inject(method = "renderSky(FI)V", at = @At("TAIL"))
    private void mcpatcher$otherDimensions(float partialTicks, int pass, CallbackInfo ci) {
        boolean end = mc.world.provider.getDimensionType().getId() == 1;
        if (!end && mc.world.provider.isSurfaceWorld() || !CustomSky.hasLayers(world)) {
            return;
        }
        GlStateManager.disableFog();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.depthMask(false);
        GlStateManager.pushMatrix();
        GlStateManager.rotate(-90.0F, 0.0F, 1.0F, 0.0F);
        CustomSky.render(world, partialTicks);
        GlStateManager.popMatrix();
        GlStateManager.depthMask(true);
        GlStateManager.enableAlpha();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        if (!end) {
            GlStateManager.disableBlend();
        }
    }

    @ModifyExpressionValue(method = "renderSky(FI)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/WorldProvider;calcSunriseSunsetColors(FF)[F"))
    private float[] mcpatcher$sunset(float[] color) {
        return CustomSky.sunset(color);
    }

    @Inject(method = "renderSky(FI)V", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/renderer/texture/TextureManager;bindTexture(Lnet/minecraft/util/ResourceLocation;)V"))
    private void mcpatcher$sun(float partialTicks, int pass, CallbackInfo ci) {
        if (CustomSky.hasLayers(world)) {
            CustomSky.colorCelestial(world, partialTicks, true);
        }
    }

    @Inject(method = "renderSky(FI)V", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/client/renderer/texture/TextureManager;bindTexture(Lnet/minecraft/util/ResourceLocation;)V"))
    private void mcpatcher$moon(float partialTicks, int pass, CallbackInfo ci) {
        if (CustomSky.hasLayers(world)) {
            CustomSky.colorCelestial(world, partialTicks, false);
        }
    }

    /** Sky layers replace the vanilla stars, as in OptiFine. */
    @ModifyExpressionValue(method = "renderSky(FI)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/WorldClient;getStarBrightness(F)F"))
    private float mcpatcher$stars(float brightness) {
        return CustomSky.hasLayers(world) ? 0.0F : brightness;
    }

    /** With the void plane hidden, the black box around a camera below the horizon goes too. */
    @ModifyExpressionValue(method = "renderSky(FI)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/WorldClient;getHorizon()D"))
    private double mcpatcher$horizon(double horizon) {
        return CustomSky.isVoidHidden() ? -1.0E6 : horizon;
    }

    @WrapOperation(method = "renderSky(FI)V", at = @At(value = "INVOKE", ordinal = 3,
            target = "Lnet/minecraft/client/renderer/GlStateManager;callList(I)V"))
    private void mcpatcher$void(int list, Operation<Void> original, float partialTicks, int pass) {
        if (CustomSky.isVoidHidden()) {
            return;
        }
        if (!CustomSky.isVoidChanged()) {
            original.call(list);
            return;
        }
        CustomSky.colorVoid(world, world.getSkyColor(mc.getRenderViewEntity(), partialTicks));
        original.call(list);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
    }
}
