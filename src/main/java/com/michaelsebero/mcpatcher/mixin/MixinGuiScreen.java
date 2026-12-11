package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.gui.LoadingScreens;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom loading-screen backgrounds. */
@Mixin(GuiScreen.class)
public abstract class MixinGuiScreen {

    @Shadow
    public int width;
    @Shadow
    public int height;

    @Inject(method = "drawBackground", at = @At("HEAD"), cancellable = true)
    private void mcpatcher$background(int tint, CallbackInfo ci) {
        if ((Object) this instanceof GuiDownloadTerrain && LoadingScreens.drawBackground(width, height)) {
            ci.cancel();
        }
    }
}
