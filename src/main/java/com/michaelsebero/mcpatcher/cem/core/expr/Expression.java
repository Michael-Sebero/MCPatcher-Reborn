package com.michaelsebero.mcpatcher.cem.core.expr;

/**
 * A compiled expression. Evaluation never throws: arithmetic follows IEEE float rules
 * (division by zero yields infinities / NaN).
 */
public interface Expression {

    float eval();
}
