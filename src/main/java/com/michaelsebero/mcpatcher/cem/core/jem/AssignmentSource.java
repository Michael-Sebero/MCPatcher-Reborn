package com.michaelsebero.mcpatcher.cem.core.jem;

/** One raw {@code "target": "expression"} animation assignment as found in JSON. */
public final class AssignmentSource {

    private final String target;
    private final String expression;

    public AssignmentSource(String target, String expression) {
        this.target = target;
        this.expression = expression;
    }

    public String getTarget() {
        return target;
    }

    public String getExpression() {
        return expression;
    }

    @Override
    public String toString() {
        return target + " = " + expression;
    }
}
