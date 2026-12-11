package com.michaelsebero.mcpatcher.cem.core;

/**
 * Sink for warnings about resource-pack content (bad JSON, unknown parts, bad expressions).
 * The core layer never logs directly; the Forge layer routes these to the {@code CEM} logger.
 */
public interface ContentLog {

    /**
     * @param file    the resource the problem was found in (e.g. {@code minecraft:optifine/cem/pig.jem})
     * @param message human readable description of the problem
     */
    void warn(String file, String message);
}
