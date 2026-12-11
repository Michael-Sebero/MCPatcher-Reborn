package com.michaelsebero.mcpatcher.cem.core.jem;

import java.util.Collections;
import java.util.List;

/**
 * Neutral description of one custom bone produced from JSON (spec 5). Inverted axes are already
 * applied to pivot, rotation and boxes; rotations are in radians.
 */
public final class BoneSpec {

    private final String id;
    private final boolean mirrorTexture;
    private final float[] pivot;
    private final float[] rotation;
    private final float scale;
    private final List<BoxSpec> boxes;
    private final List<BoneSpec> children;

    public BoneSpec(String id, boolean mirrorTexture, float[] pivot, float[] rotation, float scale,
                    List<BoxSpec> boxes, List<BoneSpec> children) {
        this.id = id;
        this.mirrorTexture = mirrorTexture;
        this.pivot = pivot.clone();
        this.rotation = rotation.clone();
        this.scale = scale;
        this.boxes = Collections.unmodifiableList(boxes);
        this.children = Collections.unmodifiableList(children);
    }

    /** @return the bone id, or {@code null} if none */
    public String getId() {
        return id;
    }

    /** Minecraft's {@code mirror} flag for this bone's boxes. */
    public boolean isMirrorTexture() {
        return mirrorTexture;
    }

    public float getPivotX() {
        return pivot[0];
    }

    public float getPivotY() {
        return pivot[1];
    }

    public float getPivotZ() {
        return pivot[2];
    }

    public float getRotationX() {
        return rotation[0];
    }

    public float getRotationY() {
        return rotation[1];
    }

    public float getRotationZ() {
        return rotation[2];
    }

    public float getScale() {
        return scale;
    }

    public List<BoxSpec> getBoxes() {
        return boxes;
    }

    public List<BoneSpec> getChildren() {
        return children;
    }
}
