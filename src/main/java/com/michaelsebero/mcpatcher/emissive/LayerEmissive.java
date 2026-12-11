package com.michaelsebero.mcpatcher.emissive;

import com.michaelsebero.mcpatcher.random.RandomEntities;
import com.michaelsebero.mcpatcher.random.Subject;
import com.michaelsebero.mcpatcher.util.EntityTextures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

/** Redraws the entity's main model with its emissive texture at full brightness. */
final class LayerEmissive implements LayerRenderer<EntityLivingBase> {

    private final RenderLivingBase<EntityLivingBase> renderer;

    LayerEmissive(RenderLivingBase<EntityLivingBase> renderer) {
        this.renderer = renderer;
    }

    @Override
    public void doRenderLayer(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float partialTicks,
                              float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        if (entity.isInvisible()) {
            return;
        }
        ResourceLocation texture = EntityTextures.get(renderer, entity);
        if (texture == null) {
            return;
        }
        texture = RandomEntities.redirect(texture, Subject.of(entity));
        ResourceLocation emissive = EmissiveTextures.forEntityTexture(texture);
        if (emissive == null) {
            return;
        }
        // bindTexture would run the random redirect again; the emissive name never has variants.
        renderer.bindTexture(emissive);
        GlStateManager.enableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(true);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        Minecraft.getMinecraft().entityRenderer.setupFogColor(true);
        renderer.getMainModel().render(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
        Minecraft.getMinecraft().entityRenderer.setupFogColor(false);
        int brightness = entity.getBrightnessForRender();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,
                (float) (brightness % 65536), (float) (brightness / 65536));
        GlStateManager.disableBlend();
        // Layers after this one expect the entity texture to be bound.
        renderer.bindTexture(texture);
    }

    @Override
    public boolean shouldCombineTextures() {
        return false;
    }
}
