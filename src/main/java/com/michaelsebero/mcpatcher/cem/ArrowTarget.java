package com.michaelsebero.mcpatcher.cem;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;

/**
 * Takes the place of a replaced part in {@link ModelBase#boxList}. Arrows stuck in a player pick a
 * random box of a random part of that list and crash on a part without boxes, so the vanilla boxes
 * stay available here; they are never drawn.
 */
final class ArrowTarget extends ModelRenderer {

    private final ModelRenderer part;

    ArrowTarget(ModelRenderer part) {
        super(new ModelBase() {
        });
        this.part = part;
        cubeList.addAll(part.cubeList);
    }

    @Override
    public void postRender(float scale) {
        part.postRender(scale);
    }
}
