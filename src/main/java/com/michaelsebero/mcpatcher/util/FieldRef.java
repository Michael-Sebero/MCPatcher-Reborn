package com.michaelsebero.mcpatcher.util;

import java.lang.reflect.Field;

/**
 * A lazily resolved reference to a (possibly private or final) field, identified by its MCP and
 * SRG names. Used only at load time.
 */
public final class FieldRef {

    private final Class<?> owner;
    private final String mcpName;
    private final String srgName;
    private Field field;
    private boolean resolved;

    public FieldRef(Class<?> owner, String mcpName, String srgName) {
        this.owner = owner;
        this.mcpName = mcpName;
        this.srgName = srgName;
    }

    private Field field() {
        if (!resolved) {
            resolved = true;
            field = Reflect.findField(owner, mcpName, srgName);
        }
        return field;
    }

    public boolean isAvailable() {
        return field() != null;
    }

    /** @return the field value, or {@code null} if the field is missing or inaccessible */
    public Object get(Object target) {
        Field f = field();
        if (f == null) {
            return null;
        }
        try {
            return f.get(target);
        } catch (IllegalAccessException | IllegalArgumentException e) {
            MCPLog.warnOnce("get:" + mcpName, "Cannot read field " + mcpName + ": " + e);
            return null;
        }
    }

    /** @return {@code true} if the value was written */
    public boolean set(Object target, Object value) {
        Field f = field();
        if (f == null) {
            return false;
        }
        try {
            f.set(target, value);
            return true;
        } catch (IllegalAccessException | IllegalArgumentException e) {
            MCPLog.warnOnce("set:" + mcpName, "Cannot write field " + mcpName + ": " + e);
            return false;
        }
    }

    @Override
    public String toString() {
        return owner.getSimpleName() + "." + mcpName + " (" + srgName + ")";
    }
}
