package com.michaelsebero.mcpatcher.cem.core.expr;

import java.util.ArrayList;
import java.util.List;

/** Splits an expression string into tokens (spec 7.1). */
final class Tokenizer {

    private Tokenizer() {
    }

    static List<Token> tokenize(String source) throws ExpressionException {
        List<Token> tokens = new ArrayList<>();
        int length = source.length();
        int i = 0;
        while (i < length) {
            char c = source.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            int start = i;
            if (isDigit(c) || (c == '.' && i + 1 < length && isDigit(source.charAt(i + 1)))) {
                i++;
                while (i < length && (isDigit(source.charAt(i)) || source.charAt(i) == '.')) {
                    i++;
                }
                String text = source.substring(start, i);
                tokens.add(new Token(Token.Type.NUMBER, text, start, parseNumber(text, start)));
                continue;
            }
            if (isIdentifierStart(c)) {
                i++;
                while (i < length && isIdentifierPart(source.charAt(i))) {
                    i++;
                }
                tokens.add(new Token(Token.Type.IDENTIFIER, source.substring(start, i), start, 0.0F));
                continue;
            }
            char next = i + 1 < length ? source.charAt(i + 1) : '\0';
            switch (c) {
                case '(':
                    tokens.add(new Token(Token.Type.OPEN_PAREN, "(", start, 0.0F));
                    i++;
                    break;
                case ')':
                    tokens.add(new Token(Token.Type.CLOSE_PAREN, ")", start, 0.0F));
                    i++;
                    break;
                case ',':
                    tokens.add(new Token(Token.Type.COMMA, ",", start, 0.0F));
                    i++;
                    break;
                case '+':
                case '-':
                case '*':
                case '/':
                case '%':
                    tokens.add(operator(String.valueOf(c), start));
                    i++;
                    break;
                case '<':
                case '>':
                case '!':
                    if (next == '=') {
                        tokens.add(operator(c + "=", start));
                        i += 2;
                    } else {
                        tokens.add(operator(String.valueOf(c), start));
                        i++;
                    }
                    break;
                case '=':
                case '&':
                case '|':
                    String pair = c == '=' ? "==" : c == '&' ? "&&" : "||";
                    if (next != pair.charAt(1)) {
                        throw new ExpressionException("Invalid operator '" + c + "' at position " + start
                                + ", expected '" + pair + "'");
                    }
                    tokens.add(operator(pair, start));
                    i += 2;
                    break;
                default:
                    throw new ExpressionException("Invalid character '" + c + "' at position " + start);
            }
        }
        return tokens;
    }

    private static Token operator(String text, int position) {
        return new Token(Token.Type.OPERATOR, text, position, 0.0F);
    }

    private static float parseNumber(String text, int position) throws ExpressionException {
        try {
            return Float.parseFloat(text);
        } catch (NumberFormatException e) {
            throw new ExpressionException("Invalid number '" + text + "' at position " + position);
        }
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static boolean isLetter(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    }

    private static boolean isIdentifierStart(char c) {
        return isLetter(c) || c == '_';
    }

    private static boolean isIdentifierPart(char c) {
        return isLetter(c) || isDigit(c) || c == '_' || c == ':' || c == '.';
    }
}
