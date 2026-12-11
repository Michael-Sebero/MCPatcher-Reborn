package com.michaelsebero.mcpatcher.cem.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Minimal assertion helpers and test registry; no test framework required. */
public final class TestSupport {

    /** A test body that may throw anything. */
    public interface TestBody {
        void run() throws Exception;
    }

    static final class TestCase {
        final String name;
        final TestBody body;

        TestCase(String name, TestBody body) {
            this.name = name;
            this.body = body;
        }
    }

    private final List<TestCase> tests = new ArrayList<>();

    public void test(String name, TestBody body) {
        tests.add(new TestCase(name, body));
    }

    List<TestCase> getTests() {
        return tests;
    }

    public static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    public static void assertEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    public static void assertFloat(float expected, float actual, float tolerance, String message) {
        boolean equal = Float.compare(expected, actual) == 0 || Math.abs(expected - actual) <= tolerance;
        if (!equal) {
            throw new AssertionError(message + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    public static void assertSame(Object expected, Object actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message + ": expected same instance <" + expected + "> but was <"
                    + actual + ">");
        }
    }

    /** A {@link ContentLog} that records warnings for later inspection. */
    public static final class RecordingLog implements ContentLog {
        public final List<String> messages = new ArrayList<>();

        @Override
        public void warn(String file, String message) {
            messages.add(file + ": " + message);
        }

        public boolean contains(String fragment) {
            for (String message : messages) {
                if (message.contains(fragment)) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public String toString() {
            return messages.toString();
        }
    }
}
