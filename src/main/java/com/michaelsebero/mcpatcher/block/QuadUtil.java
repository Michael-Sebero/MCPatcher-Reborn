package com.michaelsebero.mcpatcher.block;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;

/**
 * Vertex-data helpers for baked quads: moving a quad onto another sprite, rotating or flipping
 * its texture, splitting it into quarters and making a full-bright copy.
 */
public final class QuadUtil {

    private static final float EPSILON = 0.01F;

    private QuadUtil() {
    }

    private static int stride(VertexFormat format) {
        return format.getIntegerSize();
    }

    private static int uvIndex(VertexFormat format) {
        return format.getUvOffsetById(0) / 4;
    }

    /** The same geometry, textured with {@code to} where it was textured with its own sprite. */
    public static BakedQuad retexture(BakedQuad quad, TextureAtlasSprite to) {
        return retexture(quad, to, quad.getTintIndex());
    }

    public static BakedQuad retexture(BakedQuad quad, TextureAtlasSprite to, int tintIndex) {
        TextureAtlasSprite from = quad.getSprite();
        if (from == to && tintIndex == quad.getTintIndex()) {
            return quad;
        }
        VertexFormat format = quad.getFormat();
        int[] data = quad.getVertexData().clone();
        int stride = stride(format);
        int uv = uvIndex(format);
        for (int v = 0; v < 4; v++) {
            int i = v * stride + uv;
            float u = Float.intBitsToFloat(data[i]);
            float t = Float.intBitsToFloat(data[i + 1]);
            data[i] = Float.floatToRawIntBits(to.getInterpolatedU(from.getUnInterpolatedU(u)));
            data[i + 1] = Float.floatToRawIntBits(to.getInterpolatedV(from.getUnInterpolatedV(t)));
        }
        return new BakedQuad(data, tintIndex, quad.getFace(), to, quad.shouldApplyDiffuseLighting(), format);
    }

    /** @return the four local texture coordinates (0-16) of the quad as {@code [u0, v0, u1, v1, ...]} */
    private static float[] localUv(BakedQuad quad) {
        VertexFormat format = quad.getFormat();
        int[] data = quad.getVertexData();
        int stride = stride(format);
        int uv = uvIndex(format);
        TextureAtlasSprite sprite = quad.getSprite();
        float[] out = new float[8];
        for (int v = 0; v < 4; v++) {
            int i = v * stride + uv;
            out[v * 2] = sprite.getUnInterpolatedU(Float.intBitsToFloat(data[i]));
            out[v * 2 + 1] = sprite.getUnInterpolatedV(Float.intBitsToFloat(data[i + 1]));
        }
        return out;
    }

    /** @return {@code true} if the quad shows its whole sprite (texture coordinates 0 to 16) */
    public static boolean isFullSprite(BakedQuad quad) {
        float[] uv = localUv(quad);
        float minU = 16, maxU = 0, minV = 16, maxV = 0;
        for (int v = 0; v < 4; v++) {
            minU = Math.min(minU, uv[v * 2]);
            maxU = Math.max(maxU, uv[v * 2]);
            minV = Math.min(minV, uv[v * 2 + 1]);
            maxV = Math.max(maxV, uv[v * 2 + 1]);
        }
        return minU < EPSILON && minV < EPSILON && maxU > 16 - EPSILON && maxV > 16 - EPSILON;
    }

    /** @return {@code true} if the quad covers a whole block face */
    public static boolean isFullFace(BakedQuad quad) {
        VertexFormat format = quad.getFormat();
        int[] data = quad.getVertexData();
        int stride = stride(format);
        float[] min = {1, 1, 1};
        float[] max = {0, 0, 0};
        for (int v = 0; v < 4; v++) {
            for (int a = 0; a < 3; a++) {
                float p = Float.intBitsToFloat(data[v * stride + a]);
                min[a] = Math.min(min[a], p);
                max[a] = Math.max(max[a], p);
            }
        }
        int full = 0;
        for (int a = 0; a < 3; a++) {
            if (min[a] < EPSILON && max[a] > 1 - EPSILON) {
                full++;
            }
        }
        return full >= 2;
    }

    /**
     * Rotates the texture of a full-sprite quad by {@code quarterTurns} * 90 degrees around the
     * sprite center and optionally mirrors it horizontally.
     */
    public static BakedQuad rotateTexture(BakedQuad quad, int quarterTurns, boolean flipU) {
        if ((quarterTurns & 3) == 0 && !flipU) {
            return quad;
        }
        VertexFormat format = quad.getFormat();
        TextureAtlasSprite sprite = quad.getSprite();
        int[] data = quad.getVertexData().clone();
        int stride = stride(format);
        int uvi = uvIndex(format);
        float[] uv = localUv(quad);
        for (int v = 0; v < 4; v++) {
            float u = uv[v * 2] - 8.0F;
            float t = uv[v * 2 + 1] - 8.0F;
            if (flipU) {
                u = -u;
            }
            for (int r = 0; r < (quarterTurns & 3); r++) {
                float nu = -t;
                t = u;
                u = nu;
            }
            int i = v * stride + uvi;
            data[i] = Float.floatToRawIntBits(sprite.getInterpolatedU(u + 8.0F));
            data[i + 1] = Float.floatToRawIntBits(sprite.getInterpolatedV(t + 8.0F));
        }
        return new BakedQuad(data, quad.getTintIndex(), quad.getFace(), sprite, quad.shouldApplyDiffuseLighting(), format);
    }

    /**
     * The part of a full-sprite quad showing the local texture rectangle
     * {@code [u0,u1] x [v0,v1]} (0-16), textured with the same rectangle of {@code to}.
     */
    public static BakedQuad subQuad(BakedQuad quad, float u0, float v0, float u1, float v1, TextureAtlasSprite to) {
        VertexFormat format = quad.getFormat();
        int[] source = quad.getVertexData();
        int stride = stride(format);
        int uvi = uvIndex(format);
        float[] uv = localUv(quad);
        // Corner positions by local texture corner: index = (u is max ? 1 : 0) + (v is max ? 2 : 0).
        float[][] corner = new float[4][3];
        int[] cornerVertex = new int[4];
        for (int v = 0; v < 4; v++) {
            int key = (uv[v * 2] > 8.0F ? 1 : 0) + (uv[v * 2 + 1] > 8.0F ? 2 : 0);
            cornerVertex[key] = v;
            for (int a = 0; a < 3; a++) {
                corner[key][a] = Float.intBitsToFloat(source[v * stride + a]);
            }
        }
        int[] data = source.clone();
        for (int v = 0; v < 4; v++) {
            boolean maxU = uv[v * 2] > 8.0F;
            boolean maxV = uv[v * 2 + 1] > 8.0F;
            float nu = maxU ? u1 : u0;
            float nv = maxV ? v1 : v0;
            float s = nu / 16.0F;
            float t = nv / 16.0F;
            for (int a = 0; a < 3; a++) {
                float top = corner[0][a] + (corner[1][a] - corner[0][a]) * s;
                float bottom = corner[2][a] + (corner[3][a] - corner[2][a]) * s;
                data[v * stride + a] = Float.floatToRawIntBits(top + (bottom - top) * t);
            }
            int i = v * stride + uvi;
            data[i] = Float.floatToRawIntBits(to.getInterpolatedU(nu));
            data[i + 1] = Float.floatToRawIntBits(to.getInterpolatedV(nv));
        }
        return new BakedQuad(data, quad.getTintIndex(), quad.getFace(), to, quad.shouldApplyDiffuseLighting(), format);
    }

    /**
     * A copy of the quad textured with {@code emissive}, in the block vertex format with a full
     * light-map value: Forge's lighting pipeline keeps the brighter of that and the world light.
     */
    public static BakedQuad emissive(BakedQuad quad, TextureAtlasSprite emissive) {
        VertexFormat format = quad.getFormat();
        int[] source = quad.getVertexData();
        int stride = stride(format);
        int uvi = uvIndex(format);
        TextureAtlasSprite from = quad.getSprite();
        VertexFormat target = DefaultVertexFormats.BLOCK;
        int targetStride = target.getIntegerSize();
        int[] data = new int[targetStride * 4];
        for (int v = 0; v < 4; v++) {
            int s = v * stride;
            int d = v * targetStride;
            data[d] = source[s];
            data[d + 1] = source[s + 1];
            data[d + 2] = source[s + 2];
            data[d + 3] = -1;
            float u = Float.intBitsToFloat(source[s + uvi]);
            float t = Float.intBitsToFloat(source[s + uvi + 1]);
            data[d + 4] = Float.floatToRawIntBits(emissive.getInterpolatedU(from.getUnInterpolatedU(u)));
            data[d + 5] = Float.floatToRawIntBits(emissive.getInterpolatedV(from.getUnInterpolatedV(t)));
            data[d + 6] = 0x00F000F0;
        }
        return new BakedQuad(data, -1, quad.getFace(), emissive, false, target);
    }
}
