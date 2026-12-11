package com.michaelsebero.mcpatcher.natural;

import com.michaelsebero.mcpatcher.MCPConfig;
import com.michaelsebero.mcpatcher.block.QuadUtil;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Natural textures ({@code optifine/natural.properties}): block faces showing a listed texture are
 * randomly rotated and/or mirrored per position to break up tiling. Each line is
 * {@code <texture> = <type>} with type {@code 2} (0/180 degrees), {@code 4} (any quarter turn),
 * {@code F} (mirror) or {@code 2F} / {@code 4F}. The mod ships a default list.
 */
public final class NaturalTextures {

    private static final ResourceLocation CONFIG = new ResourceLocation("optifine/natural.properties");

    private static Map<String, int[]> byName = Collections.emptyMap();
    private static volatile Map<TextureAtlasSprite, int[]> bySprite = Collections.emptyMap();

    private NaturalTextures() {
    }

    public static void load() {
        byName = Collections.emptyMap();
        bySprite = Collections.emptyMap();
        if (!MCPConfig.naturalTextures) {
            return;
        }
        Properties properties = Resources.properties(CONFIG);
        if (properties == null) {
            properties = Resources.properties(new ResourceLocation("mcpatcher", "optifine/natural.properties"));
        }
        if (properties == null) {
            return;
        }
        Map<String, int[]> map = new HashMap<>();
        for (String key : properties.stringPropertyNames()) {
            String type = properties.getProperty(key).trim();
            int rotation = type.startsWith("4") ? 4 : type.startsWith("2") ? 2 : 1;
            boolean flip = type.endsWith("F");
            if (rotation == 1 && !flip) {
                MCPLog.warn("natural.properties: unknown type '{}' for {}", type, key);
                continue;
            }
            String name = key.trim();
            String namespace = "minecraft";
            int colon = name.indexOf(':');
            if (colon > 0) {
                namespace = name.substring(0, colon);
                name = name.substring(colon + 1);
            }
            if (name.indexOf('/') < 0) {
                name = "blocks/" + name;
            }
            map.put(namespace + ":" + name, new int[]{rotation, flip ? 1 : 0});
        }
        byName = map;
    }

    public static void resolve(TextureMap map) {
        Map<TextureAtlasSprite, int[]> sprites = new IdentityHashMap<>();
        for (Map.Entry<String, int[]> entry : byName.entrySet()) {
            TextureAtlasSprite sprite = map.getTextureExtry(entry.getKey());
            if (sprite != null) {
                sprites.put(sprite, entry.getValue());
            }
        }
        bySprite = sprites;
    }

    public static boolean isActive() {
        return !bySprite.isEmpty();
    }

    public static boolean affects(Collection<TextureAtlasSprite> sprites) {
        for (TextureAtlasSprite sprite : sprites) {
            if (bySprite.containsKey(sprite)) {
                return true;
            }
        }
        return false;
    }

    public static BakedQuad apply(BlockPos pos, BakedQuad quad) {
        int[] type = bySprite.get(quad.getSprite());
        if (type == null || quad.getFace() == null || !QuadUtil.isFullSprite(quad)) {
            return quad;
        }
        int hash = mix(pos.getX() * 0x2F0B3A49 ^ pos.getY() * 0x632BE5AB ^ pos.getZ() * 0x1B873593
                ^ quad.getFace().ordinal() * 0x7FEB352D);
        int turns = 0;
        if (type[0] == 4) {
            turns = hash & 3;
        } else if (type[0] == 2) {
            turns = (hash & 1) * 2;
        }
        boolean flip = type[1] != 0 && (hash & 4) != 0;
        return QuadUtil.rotateTexture(quad, turns, flip);
    }

    private static int mix(int h) {
        h ^= h >>> 16;
        h *= 0x7FEB352D;
        h ^= h >>> 15;
        h *= 0x846CA68B;
        h ^= h >>> 16;
        return h;
    }
}
