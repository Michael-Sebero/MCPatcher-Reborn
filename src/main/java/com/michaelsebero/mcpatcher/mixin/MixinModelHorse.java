package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.cem.AnimatedPart;
import net.minecraft.client.model.ModelHorse;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.AbstractChestHorse;
import net.minecraft.entity.passive.AbstractHorse;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws a horse with a custom model the way 1.17+ does.
 * <p>
 * 1.12 shrinks a foal with one transform for the legs, another for the body and a third for the
 * head, which pulls apart a custom model whose bones span those groups. 1.17+ (and so packs
 * written for it, such as Fresh Animations) scales the head parts as one group and the body with
 * its legs as another. Every part is drawn; the parts 1.12 skips (saddle, reins, chests) are
 * hidden by the adapter's pose hook instead, so animations can read their visibility.
 * Horses without a custom model are drawn by vanilla.
 */
@Mixin(ModelHorse.class)
public abstract class MixinModelHorse {

    @Shadow @Final private ModelRenderer head;
    @Shadow @Final private ModelRenderer horseLeftEar;
    @Shadow @Final private ModelRenderer horseRightEar;
    @Shadow @Final private ModelRenderer muleLeftEar;
    @Shadow @Final private ModelRenderer muleRightEar;
    @Shadow @Final private ModelRenderer neck;
    @Shadow @Final private ModelRenderer horseFaceRopes;
    @Shadow @Final private ModelRenderer mane;
    @Shadow @Final private ModelRenderer body;
    @Shadow @Final private ModelRenderer tailBase;
    @Shadow @Final private ModelRenderer tailMiddle;
    @Shadow @Final private ModelRenderer tailTip;
    @Shadow @Final private ModelRenderer backLeftLeg;
    @Shadow @Final private ModelRenderer backLeftShin;
    @Shadow @Final private ModelRenderer backLeftHoof;
    @Shadow @Final private ModelRenderer backRightLeg;
    @Shadow @Final private ModelRenderer backRightShin;
    @Shadow @Final private ModelRenderer backRightHoof;
    @Shadow @Final private ModelRenderer frontLeftLeg;
    @Shadow @Final private ModelRenderer frontLeftShin;
    @Shadow @Final private ModelRenderer frontLeftHoof;
    @Shadow @Final private ModelRenderer frontRightLeg;
    @Shadow @Final private ModelRenderer frontRightShin;
    @Shadow @Final private ModelRenderer frontRightHoof;
    @Shadow @Final private ModelRenderer muleLeftChest;
    @Shadow @Final private ModelRenderer muleRightChest;
    @Shadow @Final private ModelRenderer horseSaddleBottom;
    @Shadow @Final private ModelRenderer horseSaddleFront;
    @Shadow @Final private ModelRenderer horseSaddleBack;
    @Shadow @Final private ModelRenderer horseLeftSaddleRope;
    @Shadow @Final private ModelRenderer horseLeftSaddleMetal;
    @Shadow @Final private ModelRenderer horseRightSaddleRope;
    @Shadow @Final private ModelRenderer horseRightSaddleMetal;
    @Shadow @Final private ModelRenderer horseLeftFaceMetal;
    @Shadow @Final private ModelRenderer horseRightFaceMetal;
    @Shadow @Final private ModelRenderer horseLeftRein;
    @Shadow @Final private ModelRenderer horseRightRein;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void mcpatcher$renderCustom(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                                        float netHeadYaw, float headPitch, float scale, CallbackInfo ci) {
        if (!(entity instanceof AbstractHorse) || AnimatedPart.of(body).mcpatcher$getAnimator() == null) {
            return;
        }
        ci.cancel();
        boolean child = ((AbstractHorse) entity).isChild();
        boolean muleEars = entity instanceof AbstractChestHorse;

        // head parts: AgeableListModel(scaleHead, 16.2, 1.36, 2.7272, 2, 20) of 1.17+
        if (child) {
            GlStateManager.pushMatrix();
            float headScale = 1.5F / 2.7272F;
            GlStateManager.scale(headScale, headScale, headScale);
            GlStateManager.translate(0.0F, 16.2F / 16.0F, 1.36F / 16.0F);
        }
        // the mouth is a child of the head
        mcpatcher$render(scale, neck, mane, head,
                muleEars ? muleLeftEar : horseLeftEar, muleEars ? muleRightEar : horseRightEar,
                horseFaceRopes, horseLeftFaceMetal, horseRightFaceMetal, horseLeftRein, horseRightRein);
        if (child) {
            GlStateManager.popMatrix();
            GlStateManager.pushMatrix();
            GlStateManager.scale(0.5F, 0.5F, 0.5F);
            GlStateManager.translate(0.0F, 20.0F / 16.0F, 0.0F);
        }
        mcpatcher$render(scale, body, tailBase, tailMiddle, tailTip,
                backLeftLeg, backLeftShin, backLeftHoof, backRightLeg, backRightShin, backRightHoof,
                frontLeftLeg, frontLeftShin, frontLeftHoof, frontRightLeg, frontRightShin, frontRightHoof,
                horseSaddleBottom, horseSaddleFront, horseSaddleBack, horseLeftSaddleRope, horseLeftSaddleMetal,
                horseRightSaddleRope, horseRightSaddleMetal, muleLeftChest, muleRightChest);
        if (child) {
            GlStateManager.popMatrix();
        }
    }

    @Unique
    private static void mcpatcher$render(float scale, ModelRenderer... parts) {
        for (ModelRenderer part : parts) {
            part.render(scale);
        }
    }
}
