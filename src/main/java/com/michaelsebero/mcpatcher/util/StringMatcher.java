package com.michaelsebero.mcpatcher.util;

import javax.annotation.Nullable;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Matches text the way OptiFine properties do: exact text, {@code pattern:} / {@code ipattern:}
 * wildcards ({@code *} any run, {@code ?} one character) and {@code regex:} / {@code iregex:}.
 */
public final class StringMatcher {

    private final String exact;
    private final Pattern pattern;

    private StringMatcher(String exact, Pattern pattern) {
        this.exact = exact;
        this.pattern = pattern;
    }

    @Nullable
    public static StringMatcher parse(@Nullable String value) {
        if (value == null) {
            return null;
        }
        try {
            if (value.startsWith("pattern:")) {
                return new StringMatcher(null, Pattern.compile(glob(value.substring(8)), Pattern.DOTALL));
            }
            if (value.startsWith("ipattern:")) {
                return new StringMatcher(null, Pattern.compile(glob(value.substring(9)),
                        Pattern.DOTALL | Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
            }
            if (value.startsWith("regex:")) {
                return new StringMatcher(null, Pattern.compile(value.substring(6), Pattern.DOTALL));
            }
            if (value.startsWith("iregex:")) {
                return new StringMatcher(null, Pattern.compile(value.substring(7),
                        Pattern.DOTALL | Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
            }
        } catch (PatternSyntaxException e) {
            MCPLog.warn("Invalid pattern '{}': {}", value, e.getDescription());
            return null;
        }
        return new StringMatcher(value, null);
    }

    private static String glob(String glob) {
        StringBuilder regex = new StringBuilder();
        StringBuilder literal = new StringBuilder();
        for (int i = 0; i < glob.length(); i++) {
            char c = glob.charAt(i);
            if (c == '*' || c == '?') {
                if (literal.length() > 0) {
                    regex.append(Pattern.quote(literal.toString()));
                    literal.setLength(0);
                }
                regex.append(c == '*' ? ".*" : ".");
            } else {
                literal.append(c);
            }
        }
        if (literal.length() > 0) {
            regex.append(Pattern.quote(literal.toString()));
        }
        return regex.toString();
    }

    public boolean matches(@Nullable String text) {
        if (text == null) {
            return false;
        }
        return pattern == null ? exact.equals(text) : pattern.matcher(text).matches();
    }
}
