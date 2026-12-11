package com.michaelsebero.mcpatcher.cem.core.anim;

import com.michaelsebero.mcpatcher.cem.core.expr.MutableFloatVariable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * Named float slots that animations read and write: {@code var.*} / {@code varb.*} of one model,
 * kept apart for every entity it is drawn for, or {@code global_var.*} shared by all models.
 * Every slot starts at 0 (false).
 */
public final class VariableStore {

    private static final VariableStore GLOBAL = new VariableStore(() -> null);

    private final Map<String, Integer> slots = new HashMap<>();
    private final Map<Object, float[]> scoped = new WeakHashMap<>();
    private final Supplier<Object> scope;
    private float[] unscoped = new float[0];

    /**
     * @param scope supplies the object whose values are used right now (the entity being drawn),
     *              or {@code null} for values shared by every draw
     */
    public VariableStore(Supplier<Object> scope) {
        this.scope = scope;
    }

    /** The store of {@code global_var.*} and {@code global_varb.*}. */
    public static VariableStore global() {
        return GLOBAL;
    }

    /** @return the variable named {@code name}, created on first use */
    public MutableFloatVariable get(String name) {
        Integer existing = slots.get(name);
        int slot = existing != null ? existing : slots.size();
        if (existing == null) {
            slots.put(name, slot);
        }
        return new MutableFloatVariable() {
            @Override
            public float get() {
                float[] values = values();
                return slot < values.length ? values[slot] : 0.0F;
            }

            @Override
            public void set(float value) {
                values()[slot] = value;
            }
        };
    }

    private float[] values() {
        Object key = scope.get();
        int size = slots.size();
        if (key == null) {
            if (unscoped.length < size) {
                unscoped = Arrays.copyOf(unscoped, size);
            }
            return unscoped;
        }
        float[] values = scoped.get(key);
        if (values == null || values.length < size) {
            values = values == null ? new float[size] : Arrays.copyOf(values, size);
            scoped.put(key, values);
        }
        return values;
    }

    /** Forgets all per-entity values. */
    public void clear() {
        scoped.clear();
        Arrays.fill(unscoped, 0.0F);
    }
}
