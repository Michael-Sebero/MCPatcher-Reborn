package com.michaelsebero.mcpatcher.cit;

import com.michaelsebero.mcpatcher.util.StringMatcher;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTPrimitive;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

import javax.annotation.Nullable;

/**
 * One {@code nbt.<path>=<value>} condition, e.g. {@code nbt.display.Name=ipattern:*fire*}. Path
 * elements are compound keys or list indices; {@code *} matches any list element.
 */
final class NbtRule {

    private final String[] path;
    private final StringMatcher value;

    private NbtRule(String[] path, StringMatcher value) {
        this.path = path;
        this.value = value;
    }

    @Nullable
    static NbtRule parse(String key, String value) {
        StringMatcher matcher = StringMatcher.parse(value);
        if (matcher == null) {
            return null;
        }
        return new NbtRule(key.split("\\."), matcher);
    }

    boolean matches(@Nullable NBTTagCompound root) {
        return root != null && matches(root, 0);
    }

    private boolean matches(NBTBase tag, int depth) {
        if (depth == path.length) {
            return value.matches(text(tag));
        }
        String element = path[depth];
        if (tag instanceof NBTTagCompound) {
            NBTBase child = ((NBTTagCompound) tag).getTag(element);
            return child != null && matches(child, depth + 1);
        }
        if (tag instanceof NBTTagList) {
            NBTTagList list = (NBTTagList) tag;
            if (element.equals("*")) {
                for (int i = 0; i < list.tagCount(); i++) {
                    if (matches(list.get(i), depth + 1)) {
                        return true;
                    }
                }
                return false;
            }
            try {
                int index = Integer.parseInt(element);
                return index >= 0 && index < list.tagCount() && matches(list.get(index), depth + 1);
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return false;
    }

    private static String text(NBTBase tag) {
        if (tag instanceof NBTTagString) {
            return ((NBTTagString) tag).getString();
        }
        if (tag instanceof NBTPrimitive) {
            double d = ((NBTPrimitive) tag).getDouble();
            return d == Math.rint(d) && !Double.isInfinite(d) ? Long.toString((long) d) : Double.toString(d);
        }
        return tag.toString();
    }
}
