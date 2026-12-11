package com.michaelsebero.mcpatcher.cem.core.expr;

/** Thrown when an animation expression cannot be tokenized, parsed or bound. */
public class ExpressionException extends Exception {

    private static final long serialVersionUID = 1L;

    public ExpressionException(String message) {
        super(message);
    }
}
