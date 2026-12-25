package com.michaelsebero.mcpatcher.sky;

import com.michaelsebero.mcpatcher.util.Parse;

import javax.annotation.Nullable;

/**
 * The part of the 3x2 sky layout a texture covers, {@code minU minV maxU maxV} from 0 to 1. A
 * texture for only a part of the sky does not need the empty faces around it.
 */
final class SkyRegion {

    static final SkyRegion FULL = new SkyRegion(0.0, 0.0, 1.0, 1.0);

    private final double minU;
    private final double minV;
    private final double maxU;
    private final double maxV;

    private SkyRegion(double minU, double minV, double maxU, double maxV) {
        this.minU = minU;
        this.minV = minV;
        this.maxU = maxU;
        this.maxV = maxV;
    }

    /** @throws IllegalArgumentException if the text is not a valid region */
    static SkyRegion parse(String text) {
        String[] tokens = Parse.tokens(text);
        double[] c = new double[4];
        boolean valid = tokens.length == 4;
        for (int i = 0; valid && i < 4; i++) {
            c[i] = Parse.decimal(tokens[i], -1.0F);
            valid = c[i] >= 0.0 && c[i] <= 1.0;
        }
        if (!valid || c[0] >= c[2] || c[1] >= c[3]) {
            throw new IllegalArgumentException("'" + text + "' is not a region (minU minV maxU maxV, 0 to 1)");
        }
        return new SkyRegion(c[0], c[1], c[2], c[3]);
    }

    /** @return the visible part of a cube face (0-5, left to right, top row first), or {@code null} if none */
    @Nullable
    Patch onFace(int face) {
        double faceU = face % 3 / 3.0;
        double faceV = face / 3 / 2.0;
        double u0 = Math.max(minU, faceU);
        double v0 = Math.max(minV, faceV);
        double u1 = Math.min(maxU, faceU + 1.0 / 3.0);
        double v1 = Math.min(maxV, faceV + 0.5);
        if (u1 - u0 < 1.0E-3 || v1 - v0 < 1.0E-3) {
            return null;
        }
        return new Patch(
                (u0 - faceU) * 3.0, (v0 - faceV) * 2.0, (u1 - faceU) * 3.0, (v1 - faceV) * 2.0,
                (u0 - minU) / (maxU - minU), (v0 - minV) / (maxV - minV),
                (u1 - minU) / (maxU - minU), (v1 - minV) / (maxV - minV));
    }

    /** A rectangle on a cube face ({@code x}, {@code y}) and in the texture ({@code s}, {@code t}), all 0-1. */
    static final class Patch {
        final double x0;
        final double y0;
        final double x1;
        final double y1;
        final double s0;
        final double t0;
        final double s1;
        final double t1;

        Patch(double x0, double y0, double x1, double y1, double s0, double t0, double s1, double t1) {
            this.x0 = x0;
            this.y0 = y0;
            this.x1 = x1;
            this.y1 = y1;
            this.s0 = s0;
            this.t0 = t0;
            this.s1 = s1;
            this.t1 = t1;
        }
    }
}
