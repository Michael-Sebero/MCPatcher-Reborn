package com.michaelsebero.mcpatcher.cem;

import com.michaelsebero.mcpatcher.render.RenderState;
import com.michaelsebero.mcpatcher.util.EntityTextures;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;

/**
 * Custom texture of a {@code .jem} file (spec 8.3), bound while a custom bone is drawn. Afterwards
 * the texture that was bound before is bound again: the entity's, the armor's or the block entity's.
 */
final class TextureOverride {

    private static final String GLINT = "textures/misc/enchanted_item_glint.png";
    private static final String BREAKING = "textures/blocks/destroy_stage_";

    private final ResourceLocation texture;

    TextureOverride(ResourceLocation texture) {
        this.texture = texture;
    }

    /** @return the texture to bind again after drawing, or {@code null} if nothing was bound */
    @Nullable
    ResourceLocation bind() {
        ResourceLocation previous = RenderState.lastTexture();
        if (previous == null && RenderContext.getEntity() != null) {
            previous = EntityTextures.get(RenderContext.getRenderer(), RenderContext.getEntity());
        }
        if (previous == null || isOverlay(previous)) {
            return null;
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        return previous;
    }

    void restore(ResourceLocation previous) {
        RenderState.rebind(previous);
    }

    /** The enchantment glint and the block breaking cracks are drawn over the model as they are. */
    private static boolean isOverlay(ResourceLocation bound) {
        String path = bound.getPath();
        return path.equals(GLINT) || path.startsWith(BREAKING);
    }
}
