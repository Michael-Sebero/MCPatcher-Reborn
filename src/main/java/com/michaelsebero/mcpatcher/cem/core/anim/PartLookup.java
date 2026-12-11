package com.michaelsebero.mcpatcher.cem.core.anim;

/** Looks up a vanilla part of the current adapter by its JEM part name. */
public interface PartLookup {

    /** @return the part, or {@code null} if the adapter has no such part */
    BoneNode findPart(String name);
}
