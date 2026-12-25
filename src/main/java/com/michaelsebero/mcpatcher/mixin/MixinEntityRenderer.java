package com.michaelsebero.mcpatcher.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.michaelsebero.mcpatcher.colors.CustomColors;
import com.michaelsebero.mcpatcher.sky.CustomSky;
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

/** Custom light maps ({@code optifine/lightmap/world<N>.png}) and the fog of custom sky layers. */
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
    private float fogColorRed;
    @Shadow
    private float fogColorGreen;
    @Shadow
    private float fogColorBlue;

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

    @Inject(method = "updateFogColor", at = @At("HEAD"))
    private void mcpatcher$updateSky(float partialTicks, CallbackInfo ci) {
        CustomSky.update(mc.world, partialTicks);
    }

    @ModifyExpressionValue(method = "updateFogColor", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/WorldProvider;calcSunriseSunsetColors(FF)[F"))
    private float[] mcpatcher$sunsetFog(float[] color) {
        return CustomSky.sunset(color);
    }

    /** After sky, sunset and weather, before the effects of water, darkness and potions. */
    @Inject(method = "updateFogColor", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/ActiveRenderInfo;getBlockStateAtEntityViewpoint(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;F)Lnet/minecraft/block/state/IBlockState;"))
    private void mcpatcher$skyFog(float partialTicks, CallbackInfo ci) {
        CustomSky.Tint fog = CustomSky.fog();
        if (fog != null) {
            fogColorRed = fog.red(fogColorRed);
            fogColorGreen = fog.green(fogColorGreen);
            fogColorBlue = fog.blue(fogColorBlue);
        }
    }
}
