package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.sky.CustomSky;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom sky layers, drawn after the sky color and before the sun, moon and stars. */
@Mixin(RenderGlobal.class)
public abstract class MixinRenderGlobal {

    @Shadow
    private WorldClient world;

    @Unique
    private float mcpatcher$partialTicks;

    @Inject(method = "renderSky(FI)V", at = @At("HEAD"))
    private void mcpatcher$capture(float partialTicks, int pass, CallbackInfo ci) {
        mcpatcher$partialTicks = partialTicks;
    }

    @Inject(method = "renderSky(FI)V", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/multiplayer/WorldClient;getRainStrength(F)F"))
    private void mcpatcher$layers(float partialTicks, int pass, CallbackInfo ci) {
        if (world != null && CustomSky.hasLayers(world)) {
            CustomSky.render(world, partialTicks);
        }
    }

    @Inject(method = "renderSkyEnd", at = @At("TAIL"))
    private void mcpatcher$endLayers(CallbackInfo ci) {
        if (world == null || !CustomSky.hasLayers(world)) {
            return;
        }
        GlStateManager.disableFog();
        GlStateManager.depthMask(false);
        CustomSky.render(world, mcpatcher$partialTicks);
        GlStateManager.depthMask(true);
        GlStateManager.enableAlpha();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
