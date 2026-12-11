package com.michaelsebero.mcpatcher.cem.core.expr;

/** Binds identifiers used in expressions to variables. Called only while parsing (load time). */
public interface VariableResolver {

    /** A resolver that knows no variables. */
    VariableResolver NONE = name -> null;

    /** @return the variable for {@code name}, or {@code null} if the name is unknown */
    FloatVariable resolve(String name);
}
