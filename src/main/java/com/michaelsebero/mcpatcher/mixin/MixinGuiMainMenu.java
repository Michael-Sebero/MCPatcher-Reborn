package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.gui.CustomPanorama;
import net.minecraft.client.gui.GuiMainMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Panorama blur passes and overlay gradients from {@code background.properties}. */
@Mixin(GuiMainMenu.class)
public abstract class MixinGuiMainMenu {

    @Unique
    private int mcpatcher$blurCalls;

    @Shadow
    private void rotateAndBlurSkybox() {
        throw new AssertionError();
    }

    @ModifyConstant(method = "drawPanorama", constant = @Constant(intValue = 64))
    private int mcpatcher$blur1(int passes) {
        CustomPanorama.Panorama p = CustomPanorama.current();
        return p != null ? p.blur1 : passes;
    }

    @ModifyConstant(method = "rotateAndBlurSkybox", constant = @Constant(intValue = 3))
    private int mcpatcher$blur2(int passes) {
        CustomPanorama.Panorama p = CustomPanorama.current();
        return p != null ? p.blur2 : passes;
    }

    @Inject(method = "renderSkybox", at = @At("HEAD"))
    private void mcpatcher$resetBlur(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        mcpatcher$blurCalls = 0;
    }

    /** Vanilla blurs 7 times (1 + 2 x 3); blur3 sets the number of pairs. */
    @Redirect(method = "renderSkybox", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiMainMenu;rotateAndBlurSkybox()V"))
    private void mcpatcher$blur3(GuiMainMenu self) {
        CustomPanorama.Panorama p = CustomPanorama.current();
        if (p == null) {
            rotateAndBlurSkybox();
            return;
        }
        if (mcpatcher$blurCalls++ == 0) {
            int total = 1 + 2 * p.blur3;
            for (int i = 0; i < total; i++) {
                rotateAndBlurSkybox();
            }
        }
    }

    @ModifyArg(method = "drawScreen", index = 4, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/gui/GuiMainMenu;drawGradientRect(IIIIII)V"))
    private int mcpatcher$overlay1Top(int color) {
        CustomPanorama.Panorama p = CustomPanorama.current();
        return p != null ? p.overlay1Top : color;
    }

    @ModifyArg(method = "drawScreen", index = 5, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/gui/GuiMainMenu;drawGradientRect(IIIIII)V"))
    private int mcpatcher$overlay1Bottom(int color) {
        CustomPanorama.Panorama p = CustomPanorama.current();
        return p != null ? p.overlay1Bottom : color;
    }

    @ModifyArg(method = "drawScreen", index = 4, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/client/gui/GuiMainMenu;drawGradientRect(IIIIII)V"))
    private int mcpatcher$overlay2Top(int color) {
        CustomPanorama.Panorama p = CustomPanorama.current();
        return p != null ? p.overlay2Top : color;
    }

    @ModifyArg(method = "drawScreen", index = 5, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/client/gui/GuiMainMenu;drawGradientRect(IIIIII)V"))
    private int mcpatcher$overlay2Bottom(int color) {
        CustomPanorama.Panorama p = CustomPanorama.current();
        return p != null ? p.overlay2Bottom : color;
    }
}
