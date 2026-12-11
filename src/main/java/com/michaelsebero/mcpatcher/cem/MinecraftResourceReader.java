package com.michaelsebero.mcpatcher.cem;

import com.michaelsebero.mcpatcher.cem.core.jem.ResourceId;
import com.michaelsebero.mcpatcher.cem.core.jem.ResourceReader;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Reads UTF-8 text through Minecraft's resource manager, so resource-pack stacking applies. */
final class MinecraftResourceReader implements ResourceReader {

    private final IResourceManager resourceManager;

    MinecraftResourceReader(IResourceManager resourceManager) {
        this.resourceManager = resourceManager;
    }

    static ResourceLocation toLocation(ResourceId id) {
        return new ResourceLocation(id.getNamespace(), id.getPath());
    }

    @Override
    public String read(ResourceId id) throws IOException {
        try (IResource resource = resourceManager.getResource(toLocation(id));
             InputStream in = resource.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (FileNotFoundException e) {
            return null;
        }
    }

    /** @return {@code true} if the resource exists in any resource pack */
    boolean exists(ResourceId id) {
        try {
            resourceManager.getResource(toLocation(id)).close();
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
