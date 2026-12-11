package com.michaelsebero.mcpatcher.cem.core.jem;

/**
 * One box of a bone, in Minecraft model units, with inverted axes already applied.
 * Sizes may be fractional, as in OptiFine 1.17+ and Entity Model Features. The box is mapped
 * either from its texture offset, like vanilla, or by one UV rectangle per face.
 */
public final class BoxSpec {

    private final int textureU;
    private final int textureV;
    private final float x;
    private final float y;
    private final float z;
    private final float width;
    private final float height;
    private final float depth;
    private final float sizeAdd;
    private final float[][] faceUvs;

    public BoxSpec(int textureU, int textureV, float x, float y, float z,
                   float width, float height, float depth, float sizeAdd) {
        this(textureU, textureV, x, y, z, width, height, depth, sizeAdd, null);
    }

    /**
     * @param faceUvs {@code null}, or six {@code {u1, v1, u2, v2}} rectangles (each may be
     *                {@code null}) in the order down, up, north, south, west, east
     */
    public BoxSpec(int textureU, int textureV, float x, float y, float z,
                   float width, float height, float depth, float sizeAdd, float[][] faceUvs) {
        this.textureU = textureU;
        this.textureV = textureV;
        this.x = x;
        this.y = y;
        this.z = z;
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.sizeAdd = sizeAdd;
        this.faceUvs = faceUvs;
    }

    /** Six per-face UV rectangles, or {@code null} when the box uses its texture offset. */
    public float[][] getFaceUvs() {
        return faceUvs;
    }

    public int getTextureU() {
        return textureU;
    }

    public int getTextureV() {
        return textureV;
    }

    public float getX() {
        return x;
    }

    public float getY() {
        return y;
    }

    public float getZ() {
        return z;
    }

    public float getWidth() {
        return width;
    }

    public float getHeight() {
        return height;
    }

    public float getDepth() {
        return depth;
    }

    public float getSizeAdd() {
        return sizeAdd;
    }

    @Override
    public String toString() {
        return "Box[uv=" + textureU + "," + textureV + " origin=" + x + "," + y + "," + z
                + " size=" + width + "," + height + "," + depth + " add=" + sizeAdd
                + (faceUvs != null ? " faceUvs" : "") + "]";
    }
}
