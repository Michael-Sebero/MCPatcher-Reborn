package com.michaelsebero.mcpatcher.cem;

import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.PositionTextureVertex;
import net.minecraft.client.model.TexturedQuad;
import net.minecraft.client.renderer.BufferBuilder;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * A custom box with fractional sizes and, optionally, one UV rectangle per face.
 * <p>
 * Vanilla 1.12 boxes have whole-pixel sizes. Packs written for OptiFine 1.17+ and Entity Model
 * Features (Fresh Animations among them) use fractional sizes and per-face UVs for thin details
 * such as eyes, pupils and brows, so this box keeps both as floats. The texture-offset layout is
 * vanilla's; the per-face layout follows OptiFine ({@code uvDown, uvUp, uvNorth, uvSouth, uvWest,
 * uvEast}); a face without a rectangle is not drawn.
 */
final class CemBox extends ModelBox {

    static final int DOWN = 0;
    static final int UP = 1;
    static final int NORTH = 2;
    static final int SOUTH = 3;
    static final int WEST = 4;
    static final int EAST = 5;

    private final TexturedQuad[] quads;

    /**
     * @param faceUvs {@code null} to lay the faces out from {@code (u, v)} like vanilla, or six
     *                {@code {u1, v1, u2, v2}} rectangles (each may be {@code null}) in the order
     *                above
     */
    CemBox(ModelRenderer renderer, float u, float v, float x, float y, float z,
           float dx, float dy, float dz, float delta, boolean mirror, @Nullable float[][] faceUvs) {
        super(renderer, 0, 0, x, y, z, 0, 0, 0, 0.0F, false);
        float x2 = x + dx + delta;
        float y2 = y + dy + delta;
        float z2 = z + dz + delta;
        float x1 = x - delta;
        float y1 = y - delta;
        float z1 = z - delta;
        if (mirror) {
            float swap = x2;
            x2 = x1;
            x1 = swap;
        }
        PositionTextureVertex v7 = new PositionTextureVertex(x1, y1, z1, 0.0F, 0.0F);
        PositionTextureVertex v0 = new PositionTextureVertex(x2, y1, z1, 0.0F, 8.0F);
        PositionTextureVertex v1 = new PositionTextureVertex(x2, y2, z1, 8.0F, 8.0F);
        PositionTextureVertex v2 = new PositionTextureVertex(x1, y2, z1, 8.0F, 0.0F);
        PositionTextureVertex v3 = new PositionTextureVertex(x1, y1, z2, 0.0F, 0.0F);
        PositionTextureVertex v4 = new PositionTextureVertex(x2, y1, z2, 0.0F, 8.0F);
        PositionTextureVertex v5 = new PositionTextureVertex(x2, y2, z2, 8.0F, 8.0F);
        PositionTextureVertex v6 = new PositionTextureVertex(x1, y2, z2, 8.0F, 0.0F);

        PositionTextureVertex[][] faces = {
                {v4, v0, v1, v5},
                {v7, v3, v6, v2},
                {v4, v3, v7, v0},
                {v1, v2, v6, v5},
                {v0, v7, v2, v1},
                {v3, v4, v5, v6},
        };
        float[][] uvs = new float[6][];
        boolean[] reversed = new boolean[6];
        if (faceUvs == null) {
            uvs[0] = new float[]{u + dz + dx, v + dz, u + dz + dx + dz, v + dz + dy};
            uvs[1] = new float[]{u, v + dz, u + dz, v + dz + dy};
            uvs[2] = new float[]{u + dz, v, u + dz + dx, v + dz};
            uvs[3] = new float[]{u + dz + dx, v + dz, u + dz + dx + dx, v};
            uvs[4] = new float[]{u + dz, v + dz, u + dz + dx, v + dz + dy};
            uvs[5] = new float[]{u + dz + dx + dz, v + dz, u + dz + dx + dz + dx, v + dz + dy};
        } else {
            uvs[0] = faceUvs[WEST];
            uvs[1] = faceUvs[EAST];
            uvs[2] = faceUvs[UP];
            uvs[3] = faceUvs[DOWN];
            uvs[4] = faceUvs[NORTH];
            uvs[5] = faceUvs[SOUTH];
            reversed[2] = true;
            reversed[3] = true;
        }

        List<TexturedQuad> built = new ArrayList<>(6);
        for (int i = 0; i < 6; i++) {
            float[] uv = uvs[i];
            if (uv == null) {
                continue;
            }
            PositionTextureVertex[] vertices = faces[i].clone();
            if (reversed[i]) {
                uv = new float[]{uv[2], uv[3], uv[0], uv[1]};
            }
            float tw = renderer.textureWidth;
            float th = renderer.textureHeight;
            vertices[0] = vertices[0].setTexturePosition(uv[2] / tw, uv[1] / th);
            vertices[1] = vertices[1].setTexturePosition(uv[0] / tw, uv[1] / th);
            vertices[2] = vertices[2].setTexturePosition(uv[0] / tw, uv[3] / th);
            vertices[3] = vertices[3].setTexturePosition(uv[2] / tw, uv[3] / th);
            TexturedQuad quad = new TexturedQuad(vertices);
            if (mirror) {
                quad.flipFace();
            }
            if (!isFlat(vertices)) {
                built.add(quad);
            }
        }
        quads = built.toArray(new TexturedQuad[0]);
    }

    /** A face of a box that is zero thick on one of its own axes has no area and no normal. */
    private static boolean isFlat(PositionTextureVertex[] vertices) {
        double ax = vertices[1].vector3D.x - vertices[0].vector3D.x;
        double ay = vertices[1].vector3D.y - vertices[0].vector3D.y;
        double az = vertices[1].vector3D.z - vertices[0].vector3D.z;
        double bx = vertices[2].vector3D.x - vertices[1].vector3D.x;
        double by = vertices[2].vector3D.y - vertices[1].vector3D.y;
        double bz = vertices[2].vector3D.z - vertices[1].vector3D.z;
        double cx = ay * bz - az * by;
        double cy = az * bx - ax * bz;
        double cz = ax * by - ay * bx;
        return cx * cx + cy * cy + cz * cz < 1.0E-12;
    }

    @Override
    public void render(BufferBuilder buffer, float scale) {
        for (TexturedQuad quad : quads) {
            quad.draw(buffer, scale);
        }
    }
}
