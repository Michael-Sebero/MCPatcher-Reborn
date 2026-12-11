package com.michaelsebero.mcpatcher.block;

import com.michaelsebero.mcpatcher.ctm.ConnectedTextures;
import com.michaelsebero.mcpatcher.emissive.EmissiveTextures;
import com.michaelsebero.mcpatcher.natural.NaturalTextures;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.property.IExtendedBlockState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The world-block quad pipeline: better grass, connected textures, natural textures and emissive
 * overlays. {@code BlockModelRenderer.renderModel} hands every block model to {@link #wrap}; models
 * of blocks no feature touches are returned unchanged.
 */
public final class QuadPipeline {

    /** What the features may do to one block state. */
    static final class StateInfo {
        static final StateInfo NONE = new StateInfo(false, false);
        final boolean affected;
        final boolean overlayPass;

        StateInfo(boolean affected, boolean overlayPass) {
            this.affected = affected;
            this.overlayPass = overlayPass;
        }
    }

    private static final Map<IBlockState, StateInfo> CACHE = new ConcurrentHashMap<>();
    private static volatile boolean ready;

    private QuadPipeline() {
    }

    public static void clearCache() {
        CACHE.clear();
        ready = true;
    }

    private static boolean anyActive() {
        return ConnectedTextures.isActive() || NaturalTextures.isActive() || BetterGrass.isEnabled()
                || EmissiveTextures.hasBlockSprites();
    }

    static boolean hasOverlayFeatures() {
        return ConnectedTextures.isActive() || EmissiveTextures.hasBlockSprites();
    }

    private static IBlockState clean(IBlockState state) {
        return state instanceof IExtendedBlockState ? ((IExtendedBlockState) state).getClean() : state;
    }

    static StateInfo info(IBlockState state) {
        if (!ready) {
            return StateInfo.NONE;
        }
        IBlockState key = clean(state);
        StateInfo info = CACHE.get(key);
        if (info == null) {
            info = compute(key);
            CACHE.put(key, info);
        }
        return info;
    }

    private static StateInfo compute(IBlockState state) {
        Set<TextureAtlasSprite> sprites = Collections.newSetFromMap(new IdentityHashMap<>());
        try {
            IBakedModel model = Minecraft.getMinecraft().getBlockRendererDispatcher()
                    .getBlockModelShapes().getModelForState(state);
            for (BakedQuad quad : model.getQuads(state, null, 0L)) {
                sprites.add(quad.getSprite());
            }
            for (EnumFacing face : EnumFacing.values()) {
                for (BakedQuad quad : model.getQuads(state, face, 0L)) {
                    sprites.add(quad.getSprite());
                }
            }
        } catch (RuntimeException ignored) {
            // some models need extended state; the block-based features still apply
        }
        boolean emissive = false;
        for (TextureAtlasSprite sprite : sprites) {
            if (EmissiveTextures.forSprite(sprite) != null) {
                emissive = true;
                break;
            }
        }
        boolean affected = emissive
                || ConnectedTextures.affects(state, sprites)
                || NaturalTextures.affects(sprites)
                || (BetterGrass.isEnabled() && BetterGrass.affects(state));
        if (!affected) {
            return StateInfo.NONE;
        }
        boolean overlay = emissive || ConnectedTextures.hasOverlays(state, sprites);
        return new StateInfo(true, overlay);
    }

    /** @return {@code true} if the block must also be drawn in its overlay layer */
    public static boolean needsOverlayPass(IBlockState state) {
        return info(state).overlayPass;
    }

    /** Called from the {@code BlockModelRenderer} mixin with the model about to be drawn. */
    public static IBakedModel wrap(IBlockAccess world, IBakedModel model, IBlockState state, BlockPos pos) {
        if (!ready || model instanceof ContextModel || !anyActive()) {
            return model;
        }
        StateInfo info = info(state);
        if (!info.affected) {
            return model;
        }
        return new ContextModel(model, world, state, pos.toImmutable(), info);
    }

    /**
     * Runs the features over one face's quads.
     *
     * @param overlays receives overlay and emissive quads
     */
    static List<BakedQuad> process(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing side,
                                   List<BakedQuad> quads, List<BakedQuad> overlays) {
        List<BakedQuad> input = quads;
        if (BetterGrass.isEnabled() && BetterGrass.affects(state)) {
            List<BakedQuad> grass = BetterGrass.apply(world, state, pos, side, input);
            if (grass != null) {
                input = grass;
            }
        }
        List<BakedQuad> out = new ArrayList<>(input.size() + 2);
        for (BakedQuad quad : input) {
            List<BakedQuad> compact = ConnectedTextures.isActive()
                    ? ConnectedTextures.compact(world, state, pos, quad) : null;
            if (compact != null) {
                out.addAll(compact);
                continue;
            }
            BakedQuad result = ConnectedTextures.isActive()
                    ? ConnectedTextures.apply(world, state, pos, quad, overlays) : quad;
            if (result == quad && NaturalTextures.isActive()) {
                result = NaturalTextures.apply(pos, quad);
            }
            out.add(result);
        }
        if (EmissiveTextures.hasBlockSprites()) {
            for (BakedQuad quad : out) {
                TextureAtlasSprite emissive = EmissiveTextures.forSprite(quad.getSprite());
                if (emissive != null) {
                    overlays.add(QuadUtil.emissive(quad, emissive));
                }
            }
            int count = overlays.size();
            for (int i = 0; i < count; i++) {
                BakedQuad overlay = overlays.get(i);
                TextureAtlasSprite emissive = EmissiveTextures.forSprite(overlay.getSprite());
                if (emissive != null) {
                    overlays.add(QuadUtil.emissive(overlay, emissive));
                }
            }
        }
        return out;
    }
}
