package com.michaelsebero.mcpatcher.random;

import com.michaelsebero.mcpatcher.util.RangeList;
import com.michaelsebero.mcpatcher.util.StringMatcher;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTPrimitive;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/**
 * One {@code nbt.N.<path>=<value>} condition of a random-variant rule, as in OptiFine:
 * <ul>
 * <li>the path walks compound keys and list indices separated by dots; {@code *} is any element;</li>
 * <li>the value is {@code exists:true|false}, {@code raw:<snbt>} (the tag as SNBT, e.g.
 * {@code raw:1b}), {@code range:<ranges>} for numbers, a {@code pattern:} / {@code regex:} matcher
 * or plain text compared with the tag's value; a leading {@code !} negates it.</li>
 * </ul>
 */
final class NbtCondition {

    private final String[] path;
    private final boolean negated;
    @Nullable
    private final Boolean exists;
    @Nullable
    private final String raw;
    @Nullable
    private final RangeList range;
    @Nullable
    private final StringMatcher text;

    private NbtCondition(String[] path, String value) {
        this.path = path;
        this.negated = value.startsWith("!");
        String v = negated ? value.substring(1) : value;
        Boolean existsValue = null;
        String rawValue = null;
        RangeList rangeValue = null;
        StringMatcher textValue = null;
        if (v.startsWith("exists:")) {
            existsValue = Boolean.parseBoolean(v.substring("exists:".length()).trim());
        } else if (v.startsWith("raw:")) {
            rawValue = v.substring("raw:".length());
        } else if (v.startsWith("range:")) {
            rangeValue = RangeList.parse(v.substring("range:".length()));
        } else {
            textValue = StringMatcher.parse(v);
        }
        this.exists = existsValue;
        this.raw = rawValue;
        this.range = rangeValue;
        this.text = textValue;
    }

    /** @return every {@code nbt.<index>.*} condition of the rule */
    static List<NbtCondition> parseAll(Properties properties, int index) {
        String prefix = "nbt." + index + ".";
        List<NbtCondition> conditions = null;
        for (String key : properties.stringPropertyNames()) {
            if (key.startsWith(prefix) && key.length() > prefix.length()) {
                if (conditions == null) {
                    conditions = new ArrayList<>();
                }
                conditions.add(new NbtCondition(key.substring(prefix.length()).split("\\."),
                        properties.getProperty(key).trim()));
            }
        }
        return conditions == null ? Collections.emptyList() : conditions;
    }

    boolean matches(NBTTagCompound root) {
        return matches(root, 0) != negated;
    }

    private boolean matches(NBTBase tag, int depth) {
        if (depth == path.length) {
            return matchesValue(tag);
        }
        String key = path[depth];
        if (tag instanceof NBTTagCompound) {
            NBTTagCompound compound = (NBTTagCompound) tag;
            if (!compound.hasKey(key)) {
                return exists != null && !exists && depth == path.length - 1;
            }
            return matches(compound.getTag(key), depth + 1);
        }
        if (tag instanceof NBTTagList) {
            NBTTagList list = (NBTTagList) tag;
            if ("*".equals(key)) {
                for (int i = 0; i < list.tagCount(); i++) {
                    if (matches(list.get(i), depth + 1)) {
                        return true;
                    }
                }
                return false;
            }
            int i;
            try {
                i = Integer.parseInt(key);
            } catch (NumberFormatException e) {
                return false;
            }
            if (i < 0 || i >= list.tagCount()) {
                return exists != null && !exists && depth == path.length - 1;
            }
            return matches(list.get(i), depth + 1);
        }
        return false;
    }

    private boolean matchesValue(NBTBase tag) {
        if (exists != null) {
            return exists;
        }
        if (raw != null) {
            return raw.equals(tag.toString());
        }
        if (range != null) {
            return tag instanceof NBTPrimitive && range.contains((int) Math.floor(((NBTPrimitive) tag).getDouble()));
        }
        if (text == null) {
            return false;
        }
        if (tag instanceof NBTTagString) {
            return text.matches(((NBTTagString) tag).getString());
        }
        if (tag instanceof NBTPrimitive) {
            NBTPrimitive number = (NBTPrimitive) tag;
            double value = number.getDouble();
            return text.matches(value == Math.rint(value) ? Long.toString(number.getLong()) : Double.toString(value));
        }
        return text.matches(tag.toString());
    }
}
