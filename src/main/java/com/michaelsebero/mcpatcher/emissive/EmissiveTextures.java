package com.michaelsebero.mcpatcher.emissive;

import com.michaelsebero.mcpatcher.MCPConfig;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Emissive textures ({@code optifine/emissive.properties}, {@code suffix.emissive=_e}): a texture
 * {@code X_e.png} next to {@code X.png} is drawn over it at full brightness. Entities get an extra
 * render layer; blocks get extra full-bright quads (see the block quad pipeline).
 */
public final class EmissiveTextures {

    private static final ResourceLocation CONFIG = new ResourceLocation("optifine/emissive.properties");
    private static final ResourceLocation NONE = new ResourceLocation("mcpatcher", "none");

    private static String suffix;
    private static final Map<ResourceLocation, ResourceLocation> ENTITY_CACHE = new HashMap<>();
    private static volatile Map<TextureAtlasSprite, TextureAtlasSprite> blockSprites = new IdentityHashMap<>();

    private EmissiveTextures() {
    }

    /** Reads {@code emissive.properties}; also called before the block atlas is stitched. */
    public static void loadConfig() {
        suffix = null;
        if (!MCPConfig.emissiveTextures) {
            return;
        }
        Properties properties = Resources.properties(CONFIG);
        if (properties != null) {
            String value = properties.getProperty("suffix.emissive");
            if (value != null && !value.isEmpty()) {
                suffix = value;
                MCPLog.info("Emissive textures enabled with suffix '{}'", suffix);
            }
        }
    }

    public static void reload() {
        loadConfig();
        ENTITY_CACHE.clear();
    }

    @Nullable
    public static String getSuffix() {
        return suffix;
    }

    /** @return the emissive texture of an entity texture, or {@code null} */
    @Nullable
    public static ResourceLocation forEntityTexture(@Nullable ResourceLocation texture) {
        if (suffix == null || texture == null) {
            return null;
        }
        ResourceLocation emissive = ENTITY_CACHE.get(texture);
        if (emissive == null) {
            ResourceLocation candidate = Resources.withSuffix(texture, suffix);
            emissive = Resources.exists(candidate) ? candidate : NONE;
            ENTITY_CACHE.put(texture, emissive);
        }
        return emissive == NONE ? null : emissive;
    }

    /** Sets the sprite-to-emissive-sprite table after the block atlas is stitched. */
    public static void setBlockSprites(Map<TextureAtlasSprite, TextureAtlasSprite> sprites) {
        blockSprites = sprites;
    }

    /** @return the emissive sprite of a block sprite, or {@code null}; safe from chunk threads */
    @Nullable
    public static TextureAtlasSprite forSprite(TextureAtlasSprite sprite) {
        return blockSprites.get(sprite);
    }

    public static boolean hasBlockSprites() {
        return !blockSprites.isEmpty();
    }

    public static Collection<TextureAtlasSprite> emissiveBlockSources() {
        return blockSprites.keySet();
    }

    /** Adds the emissive layer to every living-entity renderer (and removes stale ones). */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void installLayers() {
        RenderManager manager = Minecraft.getMinecraft().getRenderManager();
        if (manager == null) {
            return;
        }
        List<Render<?>> renderers = new ArrayList<>(manager.entityRenderMap.values());
        renderers.addAll(manager.getSkinMap().values());
        for (Render<?> render : renderers) {
            if (!(render instanceof RenderLivingBase)) {
                continue;
            }
            List<LayerRenderer> layers = LayerAccess.layers((RenderLivingBase) render);
            if (layers == null) {
                continue;
            }
            layers.removeIf(layer -> layer instanceof LayerEmissive);
            if (suffix != null) {
                layers.add(0, new LayerEmissive((RenderLivingBase) render));
            }
        }
    }
}
