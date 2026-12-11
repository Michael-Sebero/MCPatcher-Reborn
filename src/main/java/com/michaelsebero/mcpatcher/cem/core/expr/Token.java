package com.michaelsebero.mcpatcher.cem.core.expr;

/** One lexical token of an expression. */
final class Token {

    enum Type {
        NUMBER,
        IDENTIFIER,
        OPERATOR,
        OPEN_PAREN,
        CLOSE_PAREN,
        COMMA
    }

    final Type type;
    final String text;
    /** Zero-based character offset in the source, for error messages. */
    final int position;
    /** Parsed value, only meaningful for {@link Type#NUMBER}. */
    final float number;

    Token(Type type, String text, int position, float number) {
        this.type = type;
        this.text = text;
        this.position = position;
        this.number = number;
    }

    boolean is(Type expectedType, String expectedText) {
        return type == expectedType && text.equals(expectedText);
    }

    @Override
    public String toString() {
        return "'" + text + "' at position " + position;
    }
}
