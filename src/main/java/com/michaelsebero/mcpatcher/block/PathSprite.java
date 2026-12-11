package com.michaelsebero.mcpatcher.block;

import net.minecraft.client.renderer.texture.PngSizeInfo;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import org.apache.commons.io.IOUtils;

import java.io.IOException;
import java.util.function.Function;

/**
 * An atlas sprite loaded from an arbitrary resource path (e.g. {@code optifine/ctm/glass/4.png}),
 * where vanilla would only look below {@code textures/}. The sprite's name is the full path
 * without {@code .png}.
 */
public final class PathSprite extends TextureAtlasSprite {

    private final ResourceLocation file;
    private final int mipmapLevels;

    public PathSprite(ResourceLocation file, int mipmapLevels) {
        super(spriteName(file));
        this.file = file;
        this.mipmapLevels = mipmapLevels;
    }

    /** The sprite name for a file: {@code ns:path/without/extension}. */
    public static String spriteName(ResourceLocation file) {
        String path = file.getPath();
        if (path.endsWith(".png")) {
            path = path.substring(0, path.length() - 4);
        }
        return file.getNamespace() + ":" + path;
    }

    @Override
    public boolean hasCustomLoader(IResourceManager manager, ResourceLocation location) {
        return true;
    }

    @Override
    public boolean load(IResourceManager manager, ResourceLocation location,
                        Function<ResourceLocation, TextureAtlasSprite> textureGetter) {
        IResource sizeResource = null;
        IResource resource = null;
        try {
            sizeResource = manager.getResource(file);
            PngSizeInfo size = PngSizeInfo.makeFromResource(sizeResource);
            resource = manager.getResource(file);
            boolean animated = resource.getMetadata("animation") != null;
            loadSprite(size, animated);
            loadSpriteFrames(resource, mipmapLevels + 1);
            return false;
        } catch (IOException | RuntimeException e) {
            com.michaelsebero.mcpatcher.util.MCPLog.warn("Cannot load texture {}: {}", file, e.toString());
            return true;
        } finally {
            IOUtils.closeQuietly(sizeResource);
            IOUtils.closeQuietly(resource);
        }
    }
}
