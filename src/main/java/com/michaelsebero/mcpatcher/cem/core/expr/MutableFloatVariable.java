package com.michaelsebero.mcpatcher.cem.core.expr;

/** A float value that can also be written; used as the target of an animation assignment. */
public interface MutableFloatVariable extends FloatVariable {

    void set(float value);
}
