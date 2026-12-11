package com.michaelsebero.mcpatcher.cem.core.jem;

/** Resolves texture / {@code .jpm} paths found in JEM files (spec 4.3). */
public final class PathResolver {

    private PathResolver() {
    }

    /**
     * @param basePath  directory of the {@code .jem} file, e.g. {@code optifine/cem}
     * @param path      the path string from JSON
     * @param extension required extension including the dot, e.g. {@code .png}
     */
    public static ResourceId resolve(String basePath, String path, String extension) {
        String p = path.endsWith(extension) ? path : path + extension;
        String resolved;
        if (p.indexOf('/') < 0) {
            resolved = basePath + "/" + p;
        } else if (p.startsWith("./")) {
            resolved = basePath + "/" + p.substring(2);
        } else if (p.startsWith("~/")) {
            resolved = "optifine/" + p.substring(2);
        } else {
            resolved = p;
        }
        return ResourceId.parse(resolved);
    }
}
