package com.michaelsebero.mcpatcher.cem;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.util.ResourceLocation;

/**
 * A bone built from a JEM/JPM description (spec 8.1). Adds an id and, for top bones, an optional custom texture. Animations run from {@link ModelAnimator}.
 */
public class CustomBone extends ModelRenderer {

    private final String boneId;
    private TextureOverride texture;

    public CustomBone(ModelBase textureModel, String boneId) {
        super(textureModel);
        this.boneId = boneId;
    }

    /** @return the bone id, or {@code null} */
    public String getBoneId() {
        return boneId;
    }

    public void setScale(float scale) {
        AnimatedPart part = AnimatedPart.of(this);
        for (int axis = 0; axis < 3; axis++) {
            part.mcpatcher$setScale(axis, scale);
        }
    }

    void setTexture(TextureOverride texture) {
        this.texture = texture;
    }

    @Override
    public void render(float scale) {
        if (isHidden || !showModel) {
            return;
        }
        ResourceLocation normalTexture = texture != null ? texture.bind() : null;
        // scale is applied by the ModelRenderer mixin, after the pivot and rotation like OptiFine
        super.render(scale);
        if (normalTexture != null) {
            texture.restore(normalTexture);
        }
    }
}
