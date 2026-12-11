package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.render.RenderState;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderManager.class)
public abstract class MixinRenderManager {

    @Inject(method = "renderEntity", at = @At("HEAD"))
    private void mcpatcher$push(Entity entity, double x, double y, double z, float yaw, float partialTicks,
                                boolean debug, CallbackInfo ci) {
        RenderState.push(entity);
    }

    @Inject(method = "renderEntity", at = @At("RETURN"))
    private void mcpatcher$pop(Entity entity, double x, double y, double z, float yaw, float partialTicks,
                               boolean debug, CallbackInfo ci) {
        RenderState.pop();
    }
}
