package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.cem.AnimatedPart;
import com.michaelsebero.mcpatcher.cem.ModelAnimator;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Custom entity model support on every model part, as OptiFine patches {@code ModelRenderer}:
 * <ul>
 * <li>runs the model's animations when its first part starts drawing, after the vanilla pose is
 * set ({@link ModelAnimator});</li>
 * <li>a per-axis scale, applied after the part's pivot and rotation like OptiFine;</li>
 * <li>{@code visible_boxes}: drawing the children without the part's own boxes.</li>
 * </ul>
 */
@Mixin(ModelRenderer.class)
public abstract class MixinModelRenderer implements AnimatedPart {

    @Shadow
    public float rotationPointX;
    @Shadow
    public float rotationPointY;
    @Shadow
    public float rotationPointZ;
    @Shadow
    public float rotateAngleX;
    @Shadow
    public float rotateAngleY;
    @Shadow
    public float rotateAngleZ;
    @Shadow
    public float offsetX;
    @Shadow
    public float offsetY;
    @Shadow
    public float offsetZ;
    @Shadow
    public boolean isHidden;
    @Shadow
    public boolean showModel;
    @Shadow
    public List<ModelRenderer> childModels;
    @Shadow
    private boolean compiled;
    @Shadow
    private int displayList;

    @Unique
    @Nullable
    private ModelAnimator mcpatcher$animator;
    @Unique
    private float mcpatcher$scaleX = 1.0F;
    @Unique
    private float mcpatcher$scaleY = 1.0F;
    @Unique
    private float mcpatcher$scaleZ = 1.0F;
    @Unique
    private boolean mcpatcher$boxesVisible = true;

    @Shadow
    private void compileDisplayList(float scale) {
        throw new AssertionError();
    }

    @Override
    @Nullable
    public ModelAnimator mcpatcher$getAnimator() {
        return mcpatcher$animator;
    }

    @Override
    public void mcpatcher$setAnimator(@Nullable ModelAnimator animator) {
        mcpatcher$animator = animator;
    }

    @Override
    public float mcpatcher$getScale(int axis) {
        return axis == 0 ? mcpatcher$scaleX : axis == 1 ? mcpatcher$scaleY : mcpatcher$scaleZ;
    }

    @Override
    public void mcpatcher$setScale(int axis, float scale) {
        if (axis == 0) {
            mcpatcher$scaleX = scale;
        } else if (axis == 1) {
            mcpatcher$scaleY = scale;
        } else {
            mcpatcher$scaleZ = scale;
        }
    }

    @Override
    public boolean mcpatcher$areBoxesVisible() {
        return mcpatcher$boxesVisible;
    }

    @Override
    public void mcpatcher$setBoxesVisible(boolean visible) {
        mcpatcher$boxesVisible = visible;
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void mcpatcher$render(float scale, CallbackInfo ci) {
        if (mcpatcher$animator != null) {
            mcpatcher$animator.onPartRender((ModelRenderer) (Object) this, scale);
        }
        if (mcpatcher$boxesVisible
                && mcpatcher$scaleX == 1.0F && mcpatcher$scaleY == 1.0F && mcpatcher$scaleZ == 1.0F) {
            return;
        }
        // scaled or boxes hidden: draw like OptiFine, pivot -> rotation -> scale
        ci.cancel();
        if (isHidden || !showModel) {
            return;
        }
        if (!compiled) {
            compileDisplayList(scale);
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(offsetX, offsetY, offsetZ);
        GlStateManager.translate(rotationPointX * scale, rotationPointY * scale, rotationPointZ * scale);
        if (rotateAngleZ != 0.0F) {
            GlStateManager.rotate(rotateAngleZ * (180.0F / (float) Math.PI), 0.0F, 0.0F, 1.0F);
        }
        if (rotateAngleY != 0.0F) {
            GlStateManager.rotate(rotateAngleY * (180.0F / (float) Math.PI), 0.0F, 1.0F, 0.0F);
        }
        if (rotateAngleX != 0.0F) {
            GlStateManager.rotate(rotateAngleX * (180.0F / (float) Math.PI), 1.0F, 0.0F, 0.0F);
        }
        GlStateManager.scale(mcpatcher$scaleX, mcpatcher$scaleY, mcpatcher$scaleZ);
        if (mcpatcher$boxesVisible) {
            GlStateManager.callList(displayList);
        }
        if (childModels != null) {
            for (int i = 0; i < childModels.size(); i++) {
                childModels.get(i).render(scale);
            }
        }
        GlStateManager.popMatrix();
    }

    @Inject(method = "renderWithRotation", at = @At("HEAD"))
    private void mcpatcher$animateWithRotation(float scale, CallbackInfo ci) {
        if (mcpatcher$animator != null) {
            mcpatcher$animator.onPartRender((ModelRenderer) (Object) this, scale);
        }
    }
}
