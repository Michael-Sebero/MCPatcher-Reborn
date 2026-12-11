package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.colors.CustomColors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.MobEffects;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom light maps ({@code optifine/lightmap/world<N>.png}). */
@Mixin(EntityRenderer.class)
public abstract class MixinEntityRenderer {

    @Shadow
    @Final
    private Minecraft mc;
    @Shadow
    @Final
    private int[] lightmapColors;
    @Shadow
    private float torchFlickerX;

    @Shadow
    private float getNightVisionBrightness(EntityLivingBase entity, float partialTicks) {
        throw new AssertionError();
    }

    @Inject(method = "updateLightmap", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/DynamicTexture;updateDynamicTexture()V"))
    private void mcpatcher$lightmap(float partialTicks, CallbackInfo ci) {
        if (mc.world == null || !CustomColors.hasLightMap(mc.world)) {
            return;
        }
        float nightVision = 0.0F;
        if (mc.player != null && mc.player.isPotionActive(MobEffects.NIGHT_VISION)) {
            nightVision = getNightVisionBrightness(mc.player, partialTicks);
        }
        CustomColors.updateLightMap(mc.world, lightmapColors, torchFlickerX, mc.gameSettings.gammaSetting, nightVision);
    }
}
