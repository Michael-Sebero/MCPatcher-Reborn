package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.render.RenderState;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TileEntityRendererDispatcher.class)
public abstract class MixinTileEntityRendererDispatcher {

    private static final String RENDER = "render(Lnet/minecraft/tileentity/TileEntity;DDDFIF)V";

    @Inject(method = RENDER, at = @At("HEAD"))
    private void mcpatcher$push(TileEntity tile, double x, double y, double z, float partialTicks, int destroyStage,
                                float alpha, CallbackInfo ci) {
        RenderState.push(tile);
    }

    @Inject(method = RENDER, at = @At("RETURN"))
    private void mcpatcher$pop(TileEntity tile, double x, double y, double z, float partialTicks, int destroyStage,
                               float alpha, CallbackInfo ci) {
        RenderState.pop();
    }
}
