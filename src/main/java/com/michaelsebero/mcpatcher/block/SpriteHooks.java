package com.michaelsebero.mcpatcher.block;

import com.michaelsebero.mcpatcher.Reloader;
import com.michaelsebero.mcpatcher.cit.CustomItems;
import com.michaelsebero.mcpatcher.ctm.ConnectedTextures;
import com.michaelsebero.mcpatcher.emissive.EmissiveTextures;
import com.michaelsebero.mcpatcher.natural.NaturalTextures;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Hooks around stitching the block atlas. Before stitching (after the models have registered
 * their textures) every feature that adds sprites loads its files and registers them; after
 * stitching the features look up the finished sprites.
 */
public final class SpriteHooks {

    private static TextureMap current;
    private static final List<String> EMISSIVE_CANDIDATES = new ArrayList<>();

    private SpriteHooks() {
    }

    private static boolean isBlockAtlas(TextureMap map) {
        return "textures".equals(map.getBasePath());
    }

    /** Called at the start of {@code TextureMap.loadTextureAtlas}. */
    public static void beforeStitch(TextureMap map, Map<String, TextureAtlasSprite> registered) {
        if (!isBlockAtlas(map)) {
            return;
        }
        current = map;
        try {
            Reloader.run("emissive config", EmissiveTextures::loadConfig);
            Reloader.run("connected textures", ConnectedTextures::load);
            Reloader.run("custom items", CustomItems::load);
            Reloader.run("natural textures", NaturalTextures::load);
            Reloader.run("better grass", BetterGrass::load);
            Reloader.run("emissive sprites", () -> registerEmissive(registered));
        } finally {
            current = null;
        }
    }

    /** Called from {@code TextureStitchEvent.Post}. */
    public static void afterStitch(TextureMap map) {
        if (!isBlockAtlas(map)) {
            return;
        }
        Reloader.run("connected textures", () -> ConnectedTextures.resolve(map));
        Reloader.run("custom items", () -> CustomItems.resolve(map));
        Reloader.run("natural textures", () -> NaturalTextures.resolve(map));
        Reloader.run("better grass", () -> BetterGrass.resolve(map));
        Reloader.run("emissive sprites", () -> resolveEmissive(map));
        QuadPipeline.clearCache();
        BlockLayers.updateActive();
    }

    /**
     * Registers a texture file with the atlas being stitched.
     *
     * @return the sprite name
     */
    public static String request(ResourceLocation file) {
        String path = file.getPath();
        if (path.startsWith("textures/") && path.endsWith(".png")) {
            String name = file.getNamespace() + ":" + path.substring(9, path.length() - 4);
            requestSprite(name);
            return name;
        }
        String name = PathSprite.spriteName(file);
        if (current != null && current.getTextureExtry(name) == null) {
            current.setTextureEntry(new PathSprite(file, current.getMipmapLevels()));
        }
        return name;
    }

    /** Registers a normal sprite name such as {@code minecraft:blocks/stone}. */
    public static void requestSprite(String name) {
        if (current != null && current.getTextureExtry(name) == null) {
            current.registerSprite(new ResourceLocation(name));
        }
    }

    /** @return the stitched sprite for a texture file, or {@code null} if it is not in the atlas */
    @Nullable
    public static TextureAtlasSprite lookup(TextureMap map, ResourceLocation file) {
        String path = file.getPath();
        String name;
        if (path.startsWith("textures/") && path.endsWith(".png")) {
            name = file.getNamespace() + ":" + path.substring(9, path.length() - 4);
        } else {
            name = PathSprite.spriteName(file);
        }
        return map.getTextureExtry(name);
    }

    /** The texture file of a sprite name. */
    private static ResourceLocation fileOf(TextureAtlasSprite sprite) {
        String name = sprite.getIconName();
        ResourceLocation id = new ResourceLocation(name);
        if (sprite instanceof PathSprite) {
            return new ResourceLocation(id.getNamespace(), id.getPath() + ".png");
        }
        return new ResourceLocation(id.getNamespace(), "textures/" + id.getPath() + ".png");
    }

    private static void registerEmissive(Map<String, TextureAtlasSprite> registered) {
        EMISSIVE_CANDIDATES.clear();
        String suffix = EmissiveTextures.getSuffix();
        if (suffix == null) {
            return;
        }
        for (TextureAtlasSprite sprite : new ArrayList<>(registered.values())) {
            String name = sprite.getIconName();
            if (name.endsWith(suffix)) {
                continue;
            }
            ResourceLocation emissiveFile = Resources.withSuffix(fileOf(sprite), suffix);
            if (Resources.exists(emissiveFile)) {
                request(emissiveFile);
                EMISSIVE_CANDIDATES.add(name);
            }
        }
        if (!EMISSIVE_CANDIDATES.isEmpty()) {
            MCPLog.info("Emissive block textures: {}", EMISSIVE_CANDIDATES.size());
        }
    }

    private static void resolveEmissive(TextureMap map) {
        Map<TextureAtlasSprite, TextureAtlasSprite> table = new IdentityHashMap<>();
        String suffix = EmissiveTextures.getSuffix();
        if (suffix != null) {
            for (String name : EMISSIVE_CANDIDATES) {
                TextureAtlasSprite base = map.getTextureExtry(name);
                if (base == null) {
                    continue;
                }
                TextureAtlasSprite emissive = lookup(map, Resources.withSuffix(fileOf(base), suffix));
                if (emissive != null) {
                    table.put(base, emissive);
                }
            }
        }
        EmissiveTextures.setBlockSprites(table);
    }
}
