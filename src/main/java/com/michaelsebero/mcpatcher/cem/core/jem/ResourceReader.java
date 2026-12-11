package com.michaelsebero.mcpatcher.cem.core.jem;

import java.io.IOException;

/** Reads text resources (UTF-8). The Forge layer backs this with Minecraft's resource manager. */
public interface ResourceReader {

    /**
     * @return the resource content, or {@code null} if the resource does not exist
     * @throws IOException if the resource exists but cannot be read
     */
    String read(ResourceId id) throws IOException;
}
