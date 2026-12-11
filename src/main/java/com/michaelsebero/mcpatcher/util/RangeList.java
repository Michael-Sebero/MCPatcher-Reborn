package com.michaelsebero.mcpatcher.util;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * A list of integer ranges as written in OptiFine properties: {@code "1 3-5 8-"}, with negative
 * bounds in parentheses: {@code "(-64)-(-10)"}. A range with no upper bound is open.
 */
public final class RangeList {

    private final int[] min;
    private final int[] max;

    private RangeList(int[] min, int[] max) {
        this.min = min;
        this.max = max;
    }

    /** @return the parsed list, or {@code null} if the value is absent, empty or invalid */
    @Nullable
    public static RangeList parse(@Nullable String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        List<int[]> ranges = new ArrayList<>();
        for (String token : value.trim().split("[\\s,]+")) {
            if (token.isEmpty()) {
                continue;
            }
            int[] range = parseRange(token);
            if (range == null) {
                MCPLog.warn("Invalid range '{}' in '{}'", token, value);
                return null;
            }
            ranges.add(range);
        }
        if (ranges.isEmpty()) {
            return null;
        }
        int[] mins = new int[ranges.size()];
        int[] maxs = new int[ranges.size()];
        for (int i = 0; i < mins.length; i++) {
            mins[i] = ranges.get(i)[0];
            maxs[i] = ranges.get(i)[1];
        }
        return new RangeList(mins, maxs);
    }

    /** A single closed range. */
    public static RangeList of(int min, int max) {
        return new RangeList(new int[]{min}, new int[]{max});
    }

    @Nullable
    private static int[] parseRange(String token) {
        try {
            // Split on the '-' that separates the bounds: the first '-' not at the start and not
            // inside parentheses.
            int depth = 0;
            int split = -1;
            for (int i = 0; i < token.length(); i++) {
                char c = token.charAt(i);
                if (c == '(') {
                    depth++;
                } else if (c == ')') {
                    depth--;
                } else if (c == '-' && depth == 0 && i > 0) {
                    split = i;
                    break;
                }
            }
            if (split < 0) {
                int v = number(token);
                return new int[]{v, v};
            }
            String lo = token.substring(0, split);
            String hi = token.substring(split + 1);
            int low = number(lo);
            int high = hi.isEmpty() ? Integer.MAX_VALUE : number(hi);
            return new int[]{low, high};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int number(String text) {
        String t = text.trim();
        if (t.startsWith("(") && t.endsWith(")")) {
            t = t.substring(1, t.length() - 1).trim();
        }
        return Integer.parseInt(t);
    }

    public boolean contains(int value) {
        for (int i = 0; i < min.length; i++) {
            if (value >= min[i] && value <= max[i]) {
                return true;
            }
        }
        return false;
    }

    /** @return every value of every closed range in order, or {@code null} if a range is open or huge */
    @Nullable
    public int[] values() {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < min.length; i++) {
            if ((long) max[i] - min[i] > 4096) {
                return null;
            }
            for (int v = min[i]; v <= max[i]; v++) {
                out.add(v);
            }
        }
        int[] result = new int[out.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = out.get(i);
        }
        return result;
    }
}
