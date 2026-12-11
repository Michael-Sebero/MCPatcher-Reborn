package com.michaelsebero.mcpatcher.colors;

import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

import javax.annotation.Nullable;
import java.awt.image.BufferedImage;

/**
 * A custom light map ({@code optifine/lightmap/world<N>.png}). The image is at least 16 pixels
 * wide; rows 0-15 hold sky-light colors and rows 16-31 block-light colors, by light level. The
 * column is chosen by the sun brightness (sky rows) and the torch flicker (block rows); both are
 * interpolated. Rows 32-63, if present, are used while night vision is active.
 */
final class LightMap {

    private final int width;
    private final int height;
    private final float[][] rgb;

    private LightMap(int width, int height, float[][] rgb) {
        this.width = width;
        this.height = height;
        this.rgb = rgb;
    }

    @Nullable
    static LightMap load(ResourceLocation file) {
        BufferedImage image = Resources.image(file);
        if (image == null || image.getWidth() < 16 || image.getHeight() < 32) {
            return null;
        }
        int w = image.getWidth();
        int h = image.getHeight();
        float[][] rgb = new float[w * h][3];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = image.getRGB(x, y);
                float[] out = rgb[y * w + x];
                out[0] = (c >> 16 & 255) / 255.0F;
                out[1] = (c >> 8 & 255) / 255.0F;
                out[2] = (c & 255) / 255.0F;
            }
        }
        return new LightMap(w, h, rgb);
    }

    boolean hasNightVision() {
        return height >= 64;
    }

    /** Interpolated color of {@code row} at fractional column {@code x}. */
    private void sample(int row, float x, float[] out) {
        int x0 = MathHelper.clamp((int) Math.floor(x), 0, width - 1);
        int x1 = MathHelper.clamp(x0 + 1, 0, width - 1);
        float t = x - (float) Math.floor(x);
        float[] a = rgb[row * width + x0];
        float[] b = rgb[row * width + x1];
        for (int i = 0; i < 3; i++) {
            out[i] = a[i] + (b[i] - a[i]) * t;
        }
    }

    /**
     * Fills the 16x16 light-map colors.
     *
     * @param sun       sun brightness 0-1
     * @param torch     torch flicker 0-1
     * @param gamma     brightness setting 0-1
     * @param nightVision 0 when inactive, else its strength
     */
    void fill(int[] colors, float sun, float torch, float gamma, float nightVision) {
        boolean nvRows = nightVision > 0.0F && hasNightVision();
        int base = nvRows ? 32 : 0;
        float sx = MathHelper.clamp(sun, 0.0F, 1.0F) * (width - 1);
        float tx = MathHelper.clamp(torch, 0.0F, 1.0F) * (width - 1);
        float[][] sky = new float[16][3];
        float[][] block = new float[16][3];
        for (int level = 0; level < 16; level++) {
            sample(base + level, sx, sky[level]);
            sample(base + 16 + level, tx, block[level]);
        }
        float[] c = new float[3];
        for (int s = 0; s < 16; s++) {
            for (int b = 0; b < 16; b++) {
                for (int i = 0; i < 3; i++) {
                    c[i] = Math.min(1.0F, sky[s][i] + block[b][i]);
                }
                if (nightVision > 0.0F && !nvRows) {
                    float max = Math.max(c[0], Math.max(c[1], c[2]));
                    if (max > 0.0F && max < 1.0F) {
                        float scale = 1.0F / max;
                        for (int i = 0; i < 3; i++) {
                            c[i] = c[i] * (1.0F - nightVision) + c[i] * scale * nightVision;
                        }
                    }
                }
                if (gamma > 0.0F) {
                    for (int i = 0; i < 3; i++) {
                        float inv = 1.0F - c[i];
                        float bright = 1.0F - inv * inv * inv * inv;
                        c[i] = c[i] * (1.0F - gamma) + bright * gamma;
                    }
                }
                int r = (int) (MathHelper.clamp(c[0], 0.0F, 1.0F) * 255.0F);
                int g = (int) (MathHelper.clamp(c[1], 0.0F, 1.0F) * 255.0F);
                int bl = (int) (MathHelper.clamp(c[2], 0.0F, 1.0F) * 255.0F);
                colors[s * 16 + b] = 0xFF000000 | r << 16 | g << 8 | bl;
            }
        }
    }
}
