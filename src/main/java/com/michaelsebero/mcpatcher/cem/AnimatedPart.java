package com.michaelsebero.mcpatcher.cem;

import javax.annotation.Nullable;

/**
 * Mixed into {@link net.minecraft.client.model.ModelRenderer}: the animator of the custom model
 * the part belongs to, and a per-axis scale like OptiFine's.
 */
public interface AnimatedPart {

    @Nullable
    ModelAnimator mcpatcher$getAnimator();

    void mcpatcher$setAnimator(@Nullable ModelAnimator animator);

    /** @param axis 0 = x, 1 = y, 2 = z */
    float mcpatcher$getScale(int axis);

    void mcpatcher$setScale(int axis, float scale);

    boolean mcpatcher$areBoxesVisible();

    /** {@code false} draws only the children, not the part's own boxes. */
    void mcpatcher$setBoxesVisible(boolean visible);

    static AnimatedPart of(net.minecraft.client.model.ModelRenderer part) {
        return (AnimatedPart) part;
    }
}
