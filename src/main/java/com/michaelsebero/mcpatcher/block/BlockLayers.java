package com.michaelsebero.mcpatcher.block;

import com.michaelsebero.mcpatcher.MCPConfig;
import com.michaelsebero.mcpatcher.util.BlockMatcher;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.property.IExtendedBlockState;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Render layers. Resource packs may move blocks to another layer with
 * {@code optifine/block.properties} ({@code layer.cutout_mipped=leaves glass ...}); blocks with
 * overlay or emissive quads are additionally drawn in a transparent "overlay" pass. Called from
 * {@code Block.canRenderInLayer} on the chunk builder threads.
 */
public final class BlockLayers {

    private static final ResourceLocation CONFIG = new ResourceLocation("optifine/block.properties");
    private static final ThreadLocal<int[]> BYPASS = ThreadLocal.withInitial(() -> new int[1]);

    private static volatile Map<BlockRenderLayer, List<BlockMatcher>> custom = Collections.emptyMap();
    private static final Map<IBlockState, Optional<BlockRenderLayer>> CUSTOM_CACHE = new ConcurrentHashMap<>();
    private static volatile boolean active;

    private BlockLayers() {
    }

    public static void reload() {
        CUSTOM_CACHE.clear();
        Map<BlockRenderLayer, List<BlockMatcher>> map = new EnumMap<>(BlockRenderLayer.class);
        if (MCPConfig.customBlockLayers) {
            Properties properties = Resources.properties(CONFIG);
            if (properties != null) {
                for (BlockRenderLayer layer : BlockRenderLayer.values()) {
                    String key = "layer." + layer.name().toLowerCase(java.util.Locale.ROOT);
                    String value = properties.getProperty(key);
                    if (value != null) {
                        map.put(layer, BlockMatcher.parseList(value));
                    }
                }
                if (!map.isEmpty()) {
                    MCPLog.info("Custom block layers loaded");
                }
            }
        }
        custom = map;
        updateActive();
    }

    static void updateActive() {
        active = !custom.isEmpty() || QuadPipeline.hasOverlayFeatures();
    }

    private static IBlockState clean(IBlockState state) {
        return state instanceof IExtendedBlockState ? ((IExtendedBlockState) state).getClean() : state;
    }

    @Nullable
    private static BlockRenderLayer customLayer(IBlockState state) {
        if (custom.isEmpty()) {
            return null;
        }
        IBlockState key = clean(state);
        Optional<BlockRenderLayer> layer = CUSTOM_CACHE.get(key);
        if (layer == null) {
            BlockRenderLayer found = null;
            for (Map.Entry<BlockRenderLayer, List<BlockMatcher>> entry : custom.entrySet()) {
                if (BlockMatcher.any(entry.getValue(), key)) {
                    found = entry.getKey();
                    break;
                }
            }
            layer = Optional.ofNullable(found);
            CUSTOM_CACHE.put(key, layer);
        }
        return layer.orElse(null);
    }

    /**
     * The decision for {@code Block.canRenderInLayer}.
     *
     * @return the answer, or {@code null} to let the block decide
     */
    @Nullable
    public static Boolean canRenderInLayer(IBlockState state, BlockRenderLayer layer) {
        if (!active || BYPASS.get()[0] > 0) {
            return null;
        }
        BlockRenderLayer customLayer = customLayer(state);
        boolean overlayPass = layer == overlayLayer(state) && QuadPipeline.needsOverlayPass(state);
        if (customLayer != null) {
            return layer == customLayer || overlayPass;
        }
        return overlayPass ? Boolean.TRUE : null;
    }

    /** @return whether the block itself (without the overlay pass) renders in this layer */
    public static boolean isNativeLayer(IBlockState state, BlockRenderLayer layer) {
        BlockRenderLayer customLayer = customLayer(state);
        if (customLayer != null) {
            return customLayer == layer;
        }
        int[] depth = BYPASS.get();
        depth[0]++;
        try {
            return state.getBlock().canRenderInLayer(state, layer);
        } finally {
            depth[0]--;
        }
    }

    /** The layer overlay and emissive quads are drawn in. */
    public static BlockRenderLayer overlayLayer(IBlockState state) {
        return isNativeLayer(state, BlockRenderLayer.TRANSLUCENT) ? BlockRenderLayer.TRANSLUCENT
                : BlockRenderLayer.CUTOUT_MIPPED;
    }
}
