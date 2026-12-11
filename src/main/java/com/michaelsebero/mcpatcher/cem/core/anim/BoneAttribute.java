package com.michaelsebero.mcpatcher.cem.core.anim;

/** Animatable attributes of a bone (spec 6.1). */
public enum BoneAttribute {
    /** Pivot / rotation point. */
    TX("tx"), TY("ty"), TZ("tz"),
    /** Rotation angles in radians. */
    RX("rx"), RY("ry"), RZ("rz"),
    /** Minecraft {@code offsetX/Y/Z}. */
    OX("ox"), OY("oy"), OZ("oz"),
    /** Scale; only custom bones have one. */
    SX("sx"), SY("sy"), SZ("sz"),
    /** Boolean: draw the bone and its children (OptiFine 1.17+). */
    VISIBLE("visible"),
    /** Boolean: draw the bone's own boxes; children are unaffected (OptiFine 1.17+). */
    VISIBLE_BOXES("visible_boxes");

    private final String key;

    BoneAttribute(String key) {
        this.key = key;
    }

    public String getKey() {
        return key;
    }

    public boolean isScale() {
        return this == SX || this == SY || this == SZ;
    }

    /** @return the attribute with this key, or {@code null} */
    public static BoneAttribute byKey(String key) {
        for (BoneAttribute attribute : values()) {
            if (attribute.key.equals(key)) {
                return attribute;
            }
        }
        return null;
    }
}
