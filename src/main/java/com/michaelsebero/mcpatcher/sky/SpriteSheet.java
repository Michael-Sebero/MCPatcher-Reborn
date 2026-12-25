package com.michaelsebero.mcpatcher.sky;

import java.util.Collections;
import java.util.Map;

/**
 * The frames of an animated sky texture: a grid read from top to bottom, then left to right, with
 * a duration in milliseconds per frame.
 */
final class SpriteSheet {

    static final SpriteSheet STILL = new SpriteSheet(1, 1, 1L, Collections.emptyMap(), false);

    private final int columns;
    private final int rows;
    private final long[] ends;
    private final boolean interpolate;

    /** @param overrides durations by 1-based frame number */
    SpriteSheet(int columns, int rows, long frameDuration, Map<Integer, Long> overrides, boolean interpolate) {
        this.columns = columns;
        this.rows = rows;
        this.interpolate = interpolate;
        this.ends = new long[columns * rows];
        long end = 0L;
        for (int i = 0; i < ends.length; i++) {
            Long override = overrides.get(i + 1);
            end += Math.max(1L, override != null ? override : frameDuration);
            ends[i] = end;
        }
    }

    Position at(double millis) {
        if (ends.length == 1) {
            return new Position(0, 0, 0.0F);
        }
        long total = ends[ends.length - 1];
        double t = millis % total;
        if (t < 0.0) {
            t += total;
        }
        int frame = 0;
        while (frame < ends.length - 1 && t >= ends[frame]) {
            frame++;
        }
        float blend = 0.0F;
        if (interpolate) {
            long start = frame == 0 ? 0L : ends[frame - 1];
            blend = (float) ((t - start) / (ends[frame] - start));
        }
        return new Position(frame, (frame + 1) % ends.length, blend);
    }

    /** Converts a horizontal position inside a frame (0-1) into a texture coordinate. */
    double u(int frame, double x) {
        return (frame / rows + x) / columns;
    }

    /** Converts a vertical position inside a frame (0-1) into a texture coordinate. */
    double v(int frame, double y) {
        return (frame % rows + y) / rows;
    }

    static final class Position {
        final int frame;
        final int next;
        final float blend;

        Position(int frame, int next, float blend) {
            this.frame = frame;
            this.next = next;
            this.blend = blend;
        }
    }
}
