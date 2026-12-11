package com.michaelsebero.mcpatcher.util;

import net.minecraft.item.EnumDyeColor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Small value parsers shared by the properties formats. */
public final class Parse {

    private Parse() {
    }

    public static String[] tokens(@Nullable String value) {
        if (value == null || value.trim().isEmpty()) {
            return new String[0];
        }
        return value.trim().split("[\\s,]+");
    }

    public static boolean bool(@Nullable String value, boolean fallback) {
        if (value == null) {
            return fallback;
        }
        String v = value.trim().toLowerCase(Locale.ROOT);
        if (v.equals("true")) {
            return true;
        }
        if (v.equals("false")) {
            return false;
        }
        return fallback;
    }

    public static int integer(@Nullable String value, int fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static float decimal(@Nullable String value, float fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Float.parseFloat(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** @return the list of integers, or {@code null} if absent or invalid */
    @Nullable
    public static int[] intList(@Nullable String value) {
        String[] tokens = tokens(value);
        if (tokens.length == 0) {
            return null;
        }
        List<Integer> out = new ArrayList<>();
        for (String token : tokens) {
            RangeList range = RangeList.parse(token);
            int[] values = range == null ? null : range.values();
            if (values == null) {
                MCPLog.warn("Invalid number list '{}'", value);
                return null;
            }
            for (int v : values) {
                out.add(v);
            }
        }
        int[] result = new int[out.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = out.get(i);
        }
        return result;
    }

    /** Parses an RGB color written as hex ({@code ff8800}, {@code #ff8800}, {@code 0xff8800}). */
    public static int color(@Nullable String value, int fallback) {
        if (value == null) {
            return fallback;
        }
        String v = value.trim();
        if (v.startsWith("#")) {
            v = v.substring(1);
        } else if (v.startsWith("0x") || v.startsWith("0X")) {
            v = v.substring(2);
        }
        try {
            return Integer.parseInt(v, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            MCPLog.warn("Invalid color '{}'", value);
            return fallback;
        }
    }

    /** @return the dye colors named in the value, or {@code null} if absent */
    @Nullable
    public static Set<EnumDyeColor> dyeColors(@Nullable String value) {
        String[] tokens = tokens(value);
        if (tokens.length == 0) {
            return null;
        }
        Set<EnumDyeColor> colors = EnumSet.noneOf(EnumDyeColor.class);
        for (String token : tokens) {
            EnumDyeColor color = dyeColor(token);
            if (color == null) {
                MCPLog.warn("Unknown color '{}'", token);
            } else {
                colors.add(color);
            }
        }
        return colors;
    }

    @Nullable
    public static EnumDyeColor dyeColor(String name) {
        String n = name.trim().toLowerCase(Locale.ROOT);
        if (n.equals("lightblue")) {
            n = "light_blue";
        } else if (n.equals("silver") || n.equals("lightgray") || n.equals("light_gray")) {
            n = "silver";
        }
        for (EnumDyeColor color : EnumDyeColor.values()) {
            if (color.getName().equals(n) || color.getTranslationKey().equalsIgnoreCase(n)) {
                return color;
            }
        }
        try {
            return EnumDyeColor.byMetadata(Integer.parseInt(n));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Parses {@code hh:mm} (24h clock) into world ticks, where 06:00 is tick 0. */
    public static int timeOfDay(@Nullable String value, int fallback) {
        if (value == null) {
            return fallback;
        }
        String[] parts = value.trim().split(":");
        if (parts.length != 2) {
            return fallback;
        }
        try {
            int hours = Integer.parseInt(parts[0].trim());
            int minutes = Integer.parseInt(parts[1].trim());
            int ticks = hours * 1000 + minutes * 1000 / 60 - 6000;
            return Math.floorMod(ticks, 24000);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
