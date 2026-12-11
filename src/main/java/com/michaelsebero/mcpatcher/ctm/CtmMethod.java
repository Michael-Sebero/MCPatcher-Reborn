package com.michaelsebero.mcpatcher.ctm;

import javax.annotation.Nullable;

/** The tile selection methods of {@code optifine/ctm} properties files. */
public enum CtmMethod {
    CTM("ctm", 47, false),
    CTM_COMPACT("ctm_compact", 5, false),
    HORIZONTAL("horizontal", 4, false),
    VERTICAL("vertical", 4, false),
    HORIZONTAL_VERTICAL("horizontal+vertical", 7, false),
    VERTICAL_HORIZONTAL("vertical+horizontal", 7, false),
    TOP("top", 1, false),
    RANDOM("random", 1, false),
    REPEAT("repeat", 1, false),
    FIXED("fixed", 1, false),
    OVERLAY("overlay", 17, true),
    OVERLAY_CTM("overlay_ctm", 47, true),
    OVERLAY_RANDOM("overlay_random", 1, true),
    OVERLAY_REPEAT("overlay_repeat", 1, true),
    OVERLAY_FIXED("overlay_fixed", 1, true);

    final String id;
    /** Minimum number of tiles. */
    final int tiles;
    final boolean overlay;

    CtmMethod(String id, int tiles, boolean overlay) {
        this.id = id;
        this.tiles = tiles;
        this.overlay = overlay;
    }

    @Nullable
    static CtmMethod byName(@Nullable String name) {
        if (name == null) {
            return null;
        }
        String n = name.trim();
        if (n.equals("glass")) {
            return CTM;
        }
        if (n.equals("bookshelf") || n.equals("h+v")) {
            return n.equals("h+v") ? HORIZONTAL_VERTICAL : HORIZONTAL;
        }
        if (n.equals("sandstone")) {
            return TOP;
        }
        if (n.equals("v+h")) {
            return VERTICAL_HORIZONTAL;
        }
        for (CtmMethod method : values()) {
            if (method.id.equals(n)) {
                return method;
            }
        }
        return null;
    }

    /** The method used to pick the overlay tile of the {@code overlay_*} variants. */
    CtmMethod base() {
        switch (this) {
            case OVERLAY_CTM:
                return CTM;
            case OVERLAY_RANDOM:
                return RANDOM;
            case OVERLAY_REPEAT:
                return REPEAT;
            case OVERLAY_FIXED:
                return FIXED;
            default:
                return this;
        }
    }
}
