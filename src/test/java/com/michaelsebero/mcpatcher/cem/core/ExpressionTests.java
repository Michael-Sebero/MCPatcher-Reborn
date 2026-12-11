package com.michaelsebero.mcpatcher.cem.core;

import com.michaelsebero.mcpatcher.cem.core.expr.Expression;
import com.michaelsebero.mcpatcher.cem.core.expr.ExpressionException;
import com.michaelsebero.mcpatcher.cem.core.expr.ExpressionParser;
import com.michaelsebero.mcpatcher.cem.core.expr.FloatVariable;
import com.michaelsebero.mcpatcher.cem.core.expr.TimeSource;
import com.michaelsebero.mcpatcher.cem.core.expr.VariableResolver;

import static com.michaelsebero.mcpatcher.cem.core.TestSupport.assertFloat;
import static com.michaelsebero.mcpatcher.cem.core.TestSupport.assertTrue;

/** Expression language tests, including every vector of spec 7.5. */
final class ExpressionTests {

    private static final float PI = 3.1415927F;

    private ExpressionTests() {
    }

    static void register(TestSupport suite) {
        Object[][] vectors = {
            {"1 + 2 * 3", 7F},
            {"(1 + 2) * 3", 9F},
            {"10 - 4 - 3", 3F},
            {"8 / 4 / 2", 1F},
            {"-2 * 3", -6F},
            {"1 - -1", 2F},
            {"-7 % 3", -1F},
            {"fmod(-7, 3)", 2F},
            {"frac(-1.25)", 0.75F},
            {"round(2.5)", 3F},
            {"round(-2.5)", -2F},
            {"clamp(5, 0, 1)", 1F},
            {"min(1, max(2, 3))", 1F},
            {"1 < 2 && 3 > 4", 0F},
            {"1 || 0 && 0", 1F},
            {"2 == 2 != 0", 1F},
            {"!0", 1F},
            {"!2", 0F},
            {"if(1, 5, 6)", 5F},
            {"if(0, 1, 1, 2, 3)", 2F},
            {"if(0, 1, 0, 2, 3)", 3F},
            {"pi", PI},
            {"pi()", PI},
            {".5 + 1", 1.5F},
            // additional coverage
            {"- -2", 2F},
            {"!!3", 1F},
            {"if(!1, if(0, (cos(0/4)/1.8 +0.4), 1), 0)", 0F},
            {"if(!0, 2, 0)", 2F},
            {"+4", 4F},
            {"2 * -3 + 1", -5F},
            {"1 <= 1", 1F},
            {"2 >= 3", 0F},
            {"1 != 1", 0F},
            {"7 % 3", 1F},
            {"fmod(7, -3)", -2F},
            {"abs(-3)", 3F},
            {"floor(-1.5)", -2F},
            {"ceil(1.2)", 2F},
            {"sqrt(16)", 4F},
            {"todeg(pi)", 180F},
            {"sin(0) + cos(0)", 1F},
            {"atan2(1, 1) * 4", PI},
            {"clamp(-5, 0, 1)", 0F},
            {"1.", 1F},
            {"if(0, 1, 2)", 2F},
            // OptiFine 1.17+ and Entity Model Features additions
            {"true + false", 1F},
            {"min(4, 2, 3)", 2F},
            {"max(1, 5, 3, 2)", 5F},
            {"pow(2, 10)", 1024F},
            {"signum(-3)", -1F},
            {"lerp(0.25, 0, 8)", 2F},
            {"between(2, 1, 3)", 1F},
            {"between(4, 1, 3)", 0F},
            {"equals(1, 1.05, 0.1)", 1F},
            {"in(3, 1, 2, 3)", 1F},
            {"in(4, 1, 2, 3)", 0F},
            {"ifb(0, 1, 1, 2, 3)", 2F},
            {"wrapdeg(270)", -90F},
            {"degdiff(350, 10)", 20F},
            {"keyframe(0, 1, 5, 9)", 1F},
            {"keyframe(1, 1, 5, 9)", 5F},
            {"keyframe(7, 1, 5, 9)", 9F},
            {"keyframeloop(3, 1, 5, 9)", 1F},
            {"easeinoutquad(0.5, 0, 10)", 5F},
            {"easeoutbounce(1, 0, 10)", 10F},
            {"cubicbezier(0, 3, 0, 0, 9)", 3F},
            {"catch(sqrt(4), 7)", 2F},
            {"random(5) == random(5)", 1F},
            {"print(1, 10, 6)", 6F},
        };
        for (Object[] vector : vectors) {
            String source = (String) vector[0];
            float expected = (Float) vector[1];
            suite.test("expr value: " + source, () -> assertFloat(expected, eval(source), 1e-6F, source));
        }
        suite.test("expr value: torad(180)", () -> assertFloat(PI, eval("torad(180)"), 1e-6F, "torad"));

        String[] errors = {
            "", "   ", "1 + 2 3", "(1 + 2", "1 +", "max(1)", "if(1, 2)", "foo(1)", "1 = 2", "1 & 2",
            "1.2.3", "2 $ 3", "unknown_var",
            // additional coverage
            "1 | 2", ")", "()", "min(1,)", "if(1, 2, 3, 4)", "pi(1)", "sin", "1 2", "a.b.c"
        };
        for (String source : errors) {
            suite.test("expr error: '" + source + "'", () -> expectError(source));
        }

        suite.test("expr division by zero does not throw", () -> {
            assertTrue(Float.isInfinite(eval("1 / 0")), "1/0 is infinite");
            assertTrue(Float.isNaN(eval("0 / 0")), "0/0 is NaN");
            assertTrue(Float.isNaN(eval("1 % 0")), "1%0 is NaN");
        });

        suite.test("expr time uses injected source, with and without parentheses", () -> {
            ExpressionParser parser = new ExpressionParser(VariableResolver.NONE, () -> 123.5F);
            assertFloat(123.5F, parser.parse("time").eval(), 0F, "time");
            assertFloat(124.5F, parser.parse("time() + 1").eval(), 0F, "time()");
        });

        suite.test("expr variables are read live at evaluation time", () -> {
            float[] value = {2F};
            FloatVariable variable = () -> value[0];
            VariableResolver resolver = name -> "x".equals(name) ? variable : null;
            Expression expression = new ExpressionParser(resolver, TimeSource.ZERO).parse("x * 10");
            assertFloat(20F, expression.eval(), 0F, "first");
            value[0] = 3F;
            assertFloat(30F, expression.eval(), 0F, "second");
        });

        suite.test("expr if evaluates only the chosen branch", () -> {
            int[] reads = {0};
            VariableResolver resolver = name -> () -> {
                reads[0]++;
                return 1F;
            };
            Expression expression = new ExpressionParser(resolver, TimeSource.ZERO).parse("if(1, 2, bad)");
            assertFloat(2F, expression.eval(), 0F, "value");
            assertTrue(reads[0] == 0, "else branch must not be evaluated");
        });

        suite.test("expr unary operators on variables are not folded at parse time", () -> {
            float[] alive = {0F};
            VariableResolver resolver = name -> "is_alive".equals(name) ? () -> alive[0]
                    : "is_hurt".equals(name) || "hurt_time".equals(name) ? () -> 0F : null;
            ExpressionParser parser = new ExpressionParser(resolver, TimeSource.ZERO);
            Expression die = parser.parse("if(!is_alive, if(is_hurt, (cos(hurt_time/4)/1.8 +0.4), 1), 0)");
            Expression negated = parser.parse("-sin(is_alive) - -is_alive");
            alive[0] = 1F;
            assertFloat(0F, die.eval(), 0F, "! reads the variable when evaluated");
            assertFloat((float) -Math.sin(1) + 1F, negated.eval(), 1e-6F, "- reads the variable when evaluated");
        });

        suite.test("expr identifiers may contain ':' and '.'", () -> {
            VariableResolver resolver = name -> "body:arm.rx".equals(name) ? () -> 4F : null;
            assertFloat(5F, new ExpressionParser(resolver, TimeSource.ZERO).parse("body:arm.rx + 1").eval(),
                    0F, "value");
        });
    }

    private static float eval(String source) throws ExpressionException {
        return new ExpressionParser(VariableResolver.NONE, TimeSource.ZERO).parse(source).eval();
    }

    private static void expectError(String source) {
        try {
            float value = eval(source);
            throw new AssertionError("expected an error for '" + source + "' but got " + value);
        } catch (ExpressionException expected) {
            assertTrue(expected.getMessage() != null && !expected.getMessage().isEmpty(), "message");
        }
    }
}
