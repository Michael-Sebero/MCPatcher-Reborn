package com.michaelsebero.mcpatcher.cem.core.jem;

import java.util.Collections;
import java.util.List;

/** A loaded {@code .jem} file (spec 4). */
public final class JemFile {

    private final ResourceId location;
    private final ResourceId texture;
    private final int[] textureSize;
    private final float shadowSize;
    private final List<ModelEntry> entries;

    public JemFile(ResourceId location, ResourceId texture, int[] textureSize, float shadowSize,
                   List<ModelEntry> entries) {
        this.location = location;
        this.texture = texture;
        this.textureSize = textureSize == null ? null : textureSize.clone();
        this.shadowSize = shadowSize;
        this.entries = Collections.unmodifiableList(entries);
    }

    public ResourceId getLocation() {
        return location;
    }

    /** @return the resolved custom texture, or {@code null} */
    public ResourceId getTexture() {
        return texture;
    }

    public boolean hasTextureSize() {
        return textureSize != null;
    }

    public int getTextureWidth() {
        return textureSize[0];
    }

    public int getTextureHeight() {
        return textureSize[1];
    }

    /** @return the shadow size, or a negative value if the adapter default applies */
    public float getShadowSize() {
        return shadowSize;
    }

    /** Entries that survived pre-processing and parsing, in file order. */
    public List<ModelEntry> getEntries() {
        return entries;
    }
}
