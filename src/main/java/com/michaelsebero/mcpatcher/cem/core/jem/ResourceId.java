package com.michaelsebero.mcpatcher.cem.core.jem;

/** Minecraft-independent resource location ({@code namespace:path}). */
public final class ResourceId {

    public static final String DEFAULT_NAMESPACE = "minecraft";

    private final String namespace;
    private final String path;

    public ResourceId(String namespace, String path) {
        this.namespace = namespace;
        this.path = path;
    }

    /** Parses {@code namespace:path}; without a {@code :} the namespace is {@code minecraft}. */
    public static ResourceId parse(String location) {
        int colon = location.indexOf(':');
        if (colon < 0) {
            return new ResourceId(DEFAULT_NAMESPACE, location);
        }
        return new ResourceId(location.substring(0, colon), location.substring(colon + 1));
    }

    public String getNamespace() {
        return namespace;
    }

    public String getPath() {
        return path;
    }

    /** @return the directory part of the path (everything before the last {@code /}), or "" */
    public String getDirectory() {
        int slash = path.lastIndexOf('/');
        return slash < 0 ? "" : path.substring(0, slash);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ResourceId)) {
            return false;
        }
        ResourceId that = (ResourceId) other;
        return namespace.equals(that.namespace) && path.equals(that.path);
    }

    @Override
    public int hashCode() {
        return 31 * namespace.hashCode() + path.hashCode();
    }

    @Override
    public String toString() {
        return namespace + ":" + path;
    }
}
