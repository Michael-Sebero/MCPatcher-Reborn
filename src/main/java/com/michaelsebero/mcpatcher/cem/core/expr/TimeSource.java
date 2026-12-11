package com.michaelsebero.mcpatcher.cem.core.expr;

/** Supplies the value of the {@code time} function. Injectable so tests can use a fixed value. */
public interface TimeSource {

    /** A time source that always returns 0. */
    TimeSource ZERO = () -> 0.0F;

    float time();
}
