package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.cem.ModelAnimator;
import com.michaelsebero.mcpatcher.cem.RenderContext;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom player models: when the pose is reset, and the first-person hand. */
@Mixin(RenderPlayer.class)
public abstract class MixinRenderPlayer {

    /** Before the skin layers are shown or hidden, which the reset would undo. */
    @Inject(method = "setModelVisibilities", at = @At("HEAD"))
    private void mcpatcher$resetPoses(AbstractClientPlayer player, CallbackInfo ci) {
        ModelAnimator.resetPoses(this);
    }

    @Inject(method = {"renderRightArm", "renderLeftArm"}, at = @At("HEAD"))
    private void mcpatcher$beginHand(AbstractClientPlayer player, CallbackInfo ci) {
        RenderContext.beginHand(player, (RenderPlayer) (Object) this);
    }

    @Inject(method = {"renderRightArm", "renderLeftArm"}, at = @At("RETURN"))
    private void mcpatcher$endHand(AbstractClientPlayer player, CallbackInfo ci) {
        RenderContext.endHand();
    }
}
