package com.michaelsebero.mcpatcher.emissive;

import com.michaelsebero.mcpatcher.util.FieldRef;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;

import javax.annotation.Nullable;
import java.util.List;

/** Access to {@code RenderLivingBase.layerRenderers}. */
final class LayerAccess {

    private static final FieldRef LAYERS = new FieldRef(RenderLivingBase.class, "layerRenderers", "field_177097_h");

    private LayerAccess() {
    }

    @Nullable
    @SuppressWarnings({"unchecked", "rawtypes"})
    static List<LayerRenderer> layers(RenderLivingBase<?> renderer) {
        Object value = LAYERS.get(renderer);
        return value instanceof List ? (List<LayerRenderer>) value : null;
    }
}
