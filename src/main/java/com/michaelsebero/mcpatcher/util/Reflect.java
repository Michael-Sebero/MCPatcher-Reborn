package com.michaelsebero.mcpatcher.util;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Cached lookup of non-public Minecraft members: the MCP name is tried first (development),
 * then the SRG name (production). A missing member is reported once and yields {@code null}.
 */
public final class Reflect {

    private static final Map<String, Field> FIELDS = new HashMap<>();
    private static final Map<String, Method> METHODS = new HashMap<>();

    private Reflect() {
    }

    /** Finds a field declared on {@code owner} or one of its superclasses. */
    public static Field findField(Class<?> owner, String mcpName, String srgName) {
        String key = owner.getName() + "#" + mcpName;
        if (FIELDS.containsKey(key)) {
            return FIELDS.get(key);
        }
        Field found = null;
        for (Class<?> type = owner; type != null && found == null; type = type.getSuperclass()) {
            found = declaredField(type, mcpName);
            if (found == null && srgName != null) {
                found = declaredField(type, srgName);
            }
        }
        if (found == null) {
            MCPLog.LOG.warn("Field {} ({}) not found in {}; the feature that needs it is disabled",
                    mcpName, srgName, owner.getName());
        } else {
            found.setAccessible(true);
        }
        FIELDS.put(key, found);
        return found;
    }

    /** Finds a method declared on {@code owner} or one of its superclasses. */
    public static Method findMethod(Class<?> owner, String mcpName, String srgName, Class<?>... parameters) {
        String key = owner.getName() + "#" + mcpName + Arrays.toString(parameters);
        if (METHODS.containsKey(key)) {
            return METHODS.get(key);
        }
        Method found = null;
        for (Class<?> type = owner; type != null && found == null; type = type.getSuperclass()) {
            found = declaredMethod(type, mcpName, parameters);
            if (found == null && srgName != null) {
                found = declaredMethod(type, srgName, parameters);
            }
        }
        if (found == null) {
            MCPLog.LOG.warn("Method {} ({}) not found in {}; the feature that needs it is disabled",
                    mcpName, srgName, owner.getName());
        } else {
            found.setAccessible(true);
        }
        METHODS.put(key, found);
        return found;
    }

    private static Field declaredField(Class<?> type, String name) {
        try {
            return type.getDeclaredField(name);
        } catch (NoSuchFieldException | SecurityException e) {
            return null;
        }
    }

    private static Method declaredMethod(Class<?> type, String name, Class<?>[] parameters) {
        try {
            return type.getDeclaredMethod(name, parameters);
        } catch (NoSuchMethodException | SecurityException e) {
            return null;
        }
    }
}
