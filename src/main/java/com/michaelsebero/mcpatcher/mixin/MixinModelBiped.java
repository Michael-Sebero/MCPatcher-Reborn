package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.cem.AnimatedPart;
import com.michaelsebero.mcpatcher.cem.ModelAnimator;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Armor models are drawn several times per entity (per slot and for the glint), each from the default pose. */
@Mixin(ModelBiped.class)
public abstract class MixinModelBiped {

    @Shadow
    public ModelRenderer bipedHead;

    @Inject(method = "render", at = @At("HEAD"))
    private void mcpatcher$beforeRender(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                                        float netHeadYaw, float headPitch, float scale, CallbackInfo ci) {
        ModelAnimator animator = bipedHead == null ? null : AnimatedPart.of(bipedHead).mcpatcher$getAnimator();
        if (animator != null) {
            animator.onModelRender();
        }
    }
}
