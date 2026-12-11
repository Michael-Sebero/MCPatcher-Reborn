package com.michaelsebero.mcpatcher.cit;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.EnumFacing;
import org.apache.commons.lang3.tuple.Pair;

import javax.annotation.Nullable;
import javax.vecmath.Matrix4f;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** A custom item model: new quads with the original model's display transforms. */
final class CitModel implements IBakedModel {

    private final IBakedModel original;
    private final List<BakedQuad> general;
    private final Map<EnumFacing, List<BakedQuad>> faces;

    CitModel(IBakedModel original, List<BakedQuad> general, Map<EnumFacing, List<BakedQuad>> faces) {
        this.original = original;
        this.general = general;
        this.faces = faces;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side, long rand) {
        if (side == null) {
            return general;
        }
        List<BakedQuad> list = faces.get(side);
        return list == null ? Collections.emptyList() : list;
    }

    @Override
    public boolean isAmbientOcclusion() {
        return original.isAmbientOcclusion();
    }

    @Override
    public boolean isGui3d() {
        return original.isGui3d();
    }

    @Override
    public boolean isBuiltInRenderer() {
        return false;
    }

    @Override
    public TextureAtlasSprite getParticleTexture() {
        return general.isEmpty() ? original.getParticleTexture() : general.get(0).getSprite();
    }

    @Override
    @SuppressWarnings("deprecation")
    public ItemCameraTransforms getItemCameraTransforms() {
        return original.getItemCameraTransforms();
    }

    @Override
    public ItemOverrideList getOverrides() {
        return ItemOverrideList.NONE;
    }

    @Override
    public Pair<? extends IBakedModel, Matrix4f> handlePerspective(ItemCameraTransforms.TransformType type) {
        Pair<? extends IBakedModel, Matrix4f> pair = original.handlePerspective(type);
        return Pair.of(this, pair.getRight());
    }
}
