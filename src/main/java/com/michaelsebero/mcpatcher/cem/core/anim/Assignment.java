package com.michaelsebero.mcpatcher.cem.core.anim;

import com.michaelsebero.mcpatcher.cem.core.expr.Expression;
import com.michaelsebero.mcpatcher.cem.core.expr.MutableFloatVariable;

/** {@code target = expression}, executed immediately. */
public final class Assignment {

    private final MutableFloatVariable target;
    private final Expression expression;
    private final String name;

    public Assignment(MutableFloatVariable target, Expression expression) {
        this(target, expression, "?");
    }

    public Assignment(MutableFloatVariable target, Expression expression, String name) {
        this.target = target;
        this.expression = expression;
        this.name = name;
    }

    /** Runs the assignment and writes {@code name=value} for debugging. */
    public void trace(StringBuilder out) {
        float value = expression.eval();
        target.set(value);
        out.append(name).append('=').append(value).append(' ');
    }

    public void run() {
        target.set(expression.eval());
    }
}
