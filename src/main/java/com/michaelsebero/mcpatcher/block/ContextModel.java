package com.michaelsebero.mcpatcher.block;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.client.MinecraftForgeClient;
import org.apache.commons.lang3.tuple.Pair;

import javax.annotation.Nullable;
import javax.vecmath.Matrix4f;
import java.util.ArrayList;
import java.util.List;

/**
 * A block model bound to one position for one draw call: its quads go through the
 * {@link QuadPipeline}. In the block's own layer it returns the processed quads; in the overlay
 * layer it returns the overlay and emissive quads.
 */
final class ContextModel implements IBakedModel {

    private final IBakedModel parent;
    private final IBlockAccess world;
    private final IBlockState state;
    private final BlockPos pos;
    private final QuadPipeline.StateInfo info;

    ContextModel(IBakedModel parent, IBlockAccess world, IBlockState state, BlockPos pos, QuadPipeline.StateInfo info) {
        this.parent = parent;
        this.world = world;
        this.state = state;
        this.pos = pos;
        this.info = info;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable IBlockState blockState, @Nullable EnumFacing side, long rand) {
        List<BakedQuad> quads = parent.getQuads(blockState, side, rand);
        BlockRenderLayer layer = MinecraftForgeClient.getRenderLayer();
        boolean nativePass = layer == null || BlockLayers.isNativeLayer(state, layer);
        boolean overlayPass = info.overlayPass && (layer == null || layer == BlockLayers.overlayLayer(state));
        if (!nativePass && !overlayPass) {
            return quads;
        }
        if (quads.isEmpty()) {
            return quads;
        }
        List<BakedQuad> overlays = new ArrayList<>();
        List<BakedQuad> processed;
        try {
            processed = QuadPipeline.process(world, state, pos, side, quads, overlays);
        } catch (RuntimeException e) {
            com.michaelsebero.mcpatcher.util.MCPLog.warnOnce("pipeline:" + state.getBlock(),
                    "Block quad pipeline failed for " + state + ": " + e);
            return quads;
        }
        if (nativePass && !overlayPass) {
            return processed;
        }
        if (!nativePass) {
            return overlays;
        }
        if (overlays.isEmpty()) {
            return processed;
        }
        List<BakedQuad> all = new ArrayList<>(processed.size() + overlays.size());
        all.addAll(processed);
        all.addAll(overlays);
        return all;
    }

    @Override
    public boolean isAmbientOcclusion() {
        return parent.isAmbientOcclusion();
    }

    @Override
    public boolean isAmbientOcclusion(IBlockState blockState) {
        return parent.isAmbientOcclusion(blockState);
    }

    @Override
    public boolean isGui3d() {
        return parent.isGui3d();
    }

    @Override
    public boolean isBuiltInRenderer() {
        return parent.isBuiltInRenderer();
    }

    @Override
    public TextureAtlasSprite getParticleTexture() {
        return parent.getParticleTexture();
    }

    @Override
    @SuppressWarnings("deprecation")
    public ItemCameraTransforms getItemCameraTransforms() {
        return parent.getItemCameraTransforms();
    }

    @Override
    public ItemOverrideList getOverrides() {
        return parent.getOverrides();
    }

    @Override
    public Pair<? extends IBakedModel, Matrix4f> handlePerspective(ItemCameraTransforms.TransformType type) {
        return parent.handlePerspective(type);
    }
}
