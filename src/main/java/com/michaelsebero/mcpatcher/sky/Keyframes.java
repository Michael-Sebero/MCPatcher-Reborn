package com.michaelsebero.mcpatcher.sky;

import com.michaelsebero.mcpatcher.util.Parse;

import java.util.Map;
import java.util.TreeMap;

/**
 * Values that change over a repeating cycle, written as {@code <time>=<value>} pairs separated by
 * spaces: {@code 06:00=0 07:00=1} or {@code 0=0,0,0 12000=0,180,0}. A time is {@code hh:mm} or a
 * tick. Values between two keyframes are interpolated, also across the end of the cycle.
 */
final class Keyframes {

    private final int duration;
    private final int[] times;
    private final float[][] values;

    private Keyframes(int duration, int[] times, float[][] values) {
        this.duration = duration;
        this.times = times;
        this.values = values;
    }

    static Keyframes constant(float... value) {
        return new Keyframes(1, new int[]{0}, new float[][]{value});
    }

    /** @throws IllegalArgumentException if the text is not a valid keyframe list */
    static Keyframes parse(String text, int components, int duration) {
        TreeMap<Integer, float[]> frames = new TreeMap<>();
        for (String token : text.trim().split("\\s+")) {
            int equals = token.indexOf('=');
            if (equals < 0) {
                throw new IllegalArgumentException("'" + token + "' is not written as <time>=<value>");
            }
            int time = time(token.substring(0, equals));
            if (time < 0 || time >= duration) {
                throw new IllegalArgumentException("time '" + token.substring(0, equals)
                        + "' is not within 0-" + (duration - 1));
            }
            frames.put(time, vector(token.substring(equals + 1), components));
        }
        int[] times = new int[frames.size()];
        float[][] values = new float[times.length][];
        int i = 0;
        for (Map.Entry<Integer, float[]> frame : frames.entrySet()) {
            times[i] = frame.getKey();
            values[i++] = frame.getValue();
        }
        return new Keyframes(duration, times, values);
    }

    /** @return the tick for {@code hh:mm} or a plain tick number, or -1 if it is neither */
    static int time(String text) {
        return text.indexOf(':') >= 0 ? Parse.timeOfDay(text, -1) : Parse.integer(text, -1);
    }

    private static float[] vector(String text, int components) {
        String[] parts = text.split(",");
        if (parts.length != components) {
            throw new IllegalArgumentException("'" + text + "' does not have " + components + " value(s)");
        }
        float[] vector = new float[components];
        for (int i = 0; i < components; i++) {
            float value = Parse.decimal(parts[i], Float.NaN);
            if (Float.isNaN(value) || Float.isInfinite(value)) {
                throw new IllegalArgumentException("'" + parts[i] + "' is not a number");
            }
            vector[i] = value;
        }
        return vector;
    }

    float[] at(double time) {
        double t = time % duration;
        if (t < 0.0) {
            t += duration;
        }
        int next = 0;
        while (next < times.length && times[next] <= t) {
            next++;
        }
        int previous = next == 0 ? times.length - 1 : next - 1;
        next %= times.length;
        double length = times[next] - times[previous];
        if (length <= 0.0) {
            length += duration;
        }
        double passed = t - times[previous];
        if (passed < 0.0) {
            passed += duration;
        }
        float f = (float) (passed / length);
        float[] from = values[previous];
        float[] to = values[next];
        float[] result = new float[from.length];
        for (int i = 0; i < result.length; i++) {
            result[i] = from[i] + (to[i] - from[i]) * f;
        }
        return result;
    }
}
