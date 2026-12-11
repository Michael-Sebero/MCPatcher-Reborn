package com.michaelsebero.mcpatcher.cem.core.expr;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Built-in functions and named constants of the expression language (spec 7.3), covering the
 * OptiFine set and the additions made by Entity Model Features that current packs rely on.
 * Booleans are 1 (true) and 0 (false).
 */
enum MathFunction {
    // constants
    PI("pi", 0, 0),
    E("e", 0, 0),
    TRUE("true", 0, 0),
    FALSE("false", 0, 0),
    TIME("time", 0, 0),

    // OptiFine
    SIN("sin", 1, 1),
    COS("cos", 1, 1),
    ASIN("asin", 1, 1),
    ACOS("acos", 1, 1),
    TAN("tan", 1, 1),
    ATAN("atan", 1, 1),
    ATAN2("atan2", 2, 2),
    TORAD("torad", 1, 1),
    TODEG("todeg", 1, 1),
    MIN("min", 2, -1),
    MAX("max", 2, -1),
    CLAMP("clamp", 3, 3),
    ABS("abs", 1, 1),
    FLOOR("floor", 1, 1),
    CEIL("ceil", 1, 1),
    EXP("exp", 1, 1),
    FRAC("frac", 1, 1),
    LOG("log", 1, 1),
    POW("pow", 2, 2),
    RANDOM("random", 0, 1),
    ROUND("round", 1, 1),
    SIGNUM("signum", 1, 1),
    SQRT("sqrt", 1, 1),
    FMOD("fmod", 2, 2),
    LERP("lerp", 3, 3),
    PRINT("print", 3, 3),
    PRINTB("printb", 3, 3),
    BETWEEN("between", 3, 3),
    EQUALS("equals", 3, 3),
    IN("in", 2, -1),
    /** Variadic: odd argument count of at least 3. */
    IF("if", -1, -1),

    // Entity Model Features
    IFB("ifb", -1, -1),
    RANDOMB("randomb", 0, 1),
    CATCH("catch", 2, 3),
    WRAPDEG("wrapdeg", 1, 1),
    WRAPRAD("wraprad", 1, 1),
    DEGDIFF("degdiff", 2, 2),
    RADDIFF("raddiff", 2, 2),
    KEYFRAME("keyframe", 2, -1),
    KEYFRAMELOOP("keyframeloop", 2, -1),
    CATMULLROM("catmullrom", 5, 5),
    HERMITE("hermite", 5, 5),
    CUBICBEZIER("cubicbezier", 5, 5),
    QUADBEZIER("quadbezier", 4, 4),
    EASEINOUT("easeinout", 3, 3),
    EASEIN("easein", 3, 3),
    EASEOUT("easeout", 3, 3),
    CUBICEASEINOUT("cubiceaseinout", 3, 3),
    CUBICEASEIN("cubiceasein", 3, 3),
    CUBICEASEOUT("cubiceaseout", 3, 3),
    EASEINSINE("easeinsine", 3, 3),
    EASEOUTSINE("easeoutsine", 3, 3),
    EASEINOUTSINE("easeinoutsine", 3, 3),
    EASEINQUAD("easeinquad", 3, 3),
    EASEOUTQUAD("easeoutquad", 3, 3),
    EASEINOUTQUAD("easeinoutquad", 3, 3),
    EASEINCUBIC("easeincubic", 3, 3),
    EASEOUTCUBIC("easeoutcubic", 3, 3),
    EASEINOUTCUBIC("easeinoutcubic", 3, 3),
    EASEINQUART("easeinquart", 3, 3),
    EASEOUTQUART("easeoutquart", 3, 3),
    EASEINOUTQUART("easeinoutquart", 3, 3),
    EASEINQUINT("easeinquint", 3, 3),
    EASEOUTQUINT("easeoutquint", 3, 3),
    EASEINOUTQUINT("easeinoutquint", 3, 3),
    EASEINEXPO("easeinexpo", 3, 3),
    EASEOUTEXPO("easeoutexpo", 3, 3),
    EASEINOUTEXPO("easeinoutexpo", 3, 3),
    EASEINCIRC("easeincirc", 3, 3),
    EASEOUTCIRC("easeoutcirc", 3, 3),
    EASEINOUTCIRC("easeinoutcirc", 3, 3),
    EASEINELASTIC("easeinelastic", 3, 3),
    EASEOUTELASTIC("easeoutelastic", 3, 3),
    EASEINOUTELASTIC("easeinoutelastic", 3, 3),
    EASEINBACK("easeinback", 3, 3),
    EASEOUTBACK("easeoutback", 3, 3),
    EASEINOUTBACK("easeinoutback", 3, 3),
    EASEINBOUNCE("easeinbounce", 3, 3),
    EASEOUTBOUNCE("easeoutbounce", 3, 3),
    EASEINOUTBOUNCE("easeinoutbounce", 3, 3);

    private static final Map<String, MathFunction> BY_NAME = new HashMap<>();

    static {
        for (MathFunction function : values()) {
            BY_NAME.put(function.functionName, function);
        }
    }

    private static final float PI_F = (float) Math.PI;

    final String functionName;
    private final int minArgs;
    /** -1: unbounded; with {@code minArgs == -1}: the if-style odd count of at least 3. */
    private final int maxArgs;

    MathFunction(String functionName, int minArgs, int maxArgs) {
        this.functionName = functionName;
        this.minArgs = minArgs;
        this.maxArgs = maxArgs;
    }

    static MathFunction byName(String name) {
        return BY_NAME.get(name);
    }

    boolean acceptsArgumentCount(int count) {
        if (minArgs < 0) {
            return count >= 3 && count % 2 == 1;
        }
        return count >= minArgs && (maxArgs < 0 || count <= maxArgs);
    }

    String describeArity() {
        if (minArgs < 0) {
            return "an odd number (at least 3) of arguments";
        }
        if (maxArgs < 0) {
            return "at least " + minArgs + " argument(s)";
        }
        return minArgs == maxArgs ? minArgs + " argument(s)" : minArgs + " to " + maxArgs + " argument(s)";
    }

    /** @return {@code false} for functions whose result may change between calls with the same arguments */
    boolean isPure() {
        switch (this) {
            case TIME:
                return false;
            case RANDOM:
            case RANDOMB:
                // seeded forms are deterministic, but the unseeded form is not; decided per call
                return false;
            default:
                return true;
        }
    }

    /**
     * Evaluates the function. Arguments are evaluated lazily, so only the selected branch of
     * {@code if} runs. Not used for {@link #TIME}.
     */
    float apply(Expression[] args) {
        switch (this) {
            case PI:
                return PI_F;
            case E:
                return (float) Math.E;
            case TRUE:
                return 1.0F;
            case FALSE:
                return 0.0F;
            case SIN:
                return (float) Math.sin(args[0].eval());
            case COS:
                return (float) Math.cos(args[0].eval());
            case ASIN:
                return (float) Math.asin(args[0].eval());
            case ACOS:
                return (float) Math.acos(args[0].eval());
            case TAN:
                return (float) Math.tan(args[0].eval());
            case ATAN:
                return (float) Math.atan(args[0].eval());
            case ATAN2:
                return (float) Math.atan2(args[0].eval(), args[1].eval());
            case TORAD:
                return (float) Math.toRadians(args[0].eval());
            case TODEG:
                return (float) Math.toDegrees(args[0].eval());
            case MIN: {
                float result = args[0].eval();
                for (int i = 1; i < args.length; i++) {
                    result = Math.min(result, args[i].eval());
                }
                return result;
            }
            case MAX: {
                float result = args[0].eval();
                for (int i = 1; i < args.length; i++) {
                    result = Math.max(result, args[i].eval());
                }
                return result;
            }
            case CLAMP:
                return clamp(args[0].eval(), args[1].eval(), args[2].eval());
            case ABS:
                return Math.abs(args[0].eval());
            case FLOOR:
                return (float) Math.floor(args[0].eval());
            case CEIL:
                return (float) Math.ceil(args[0].eval());
            case EXP:
                return (float) Math.exp(args[0].eval());
            case FRAC:
                return frac(args[0].eval());
            case LOG: {
                float x = args[0].eval();
                return x < 0.0F ? 0.0F : (float) Math.log(x);
            }
            case POW:
                return (float) Math.pow(args[0].eval(), args[1].eval());
            case RANDOM:
                return args.length == 0 ? ThreadLocalRandom.current().nextFloat() : seeded(args[0].eval());
            case RANDOMB:
                return bool(args.length == 0 ? ThreadLocalRandom.current().nextBoolean() : seeded(args[0].eval()) >= 0.5F);
            case ROUND:
                return (float) Math.floor(args[0].eval() + 0.5F);
            case SIGNUM:
                return Math.signum(args[0].eval());
            case SQRT: {
                float x = args[0].eval();
                return x < 0.0F ? 0.0F : (float) Math.sqrt(x);
            }
            case FMOD: {
                float a = args[0].eval();
                float b = args[1].eval();
                return a - b * (float) Math.floor(a / b);
            }
            case LERP:
                return lerp(args[0].eval(), args[1].eval(), args[2].eval());
            case PRINT:
            case PRINTB:
                return args[2].eval();
            case BETWEEN: {
                float x = args[0].eval();
                return bool(x >= args[1].eval() && x <= args[2].eval());
            }
            case EQUALS:
                return bool(Math.abs(args[1].eval() - args[0].eval()) <= args[2].eval());
            case IN: {
                float x = args[0].eval();
                for (int i = 1; i < args.length; i++) {
                    if (x == args[i].eval()) {
                        return 1.0F;
                    }
                }
                return 0.0F;
            }
            case IF:
            case IFB: {
                int last = args.length - 1;
                for (int i = 0; i < last; i += 2) {
                    if (args[i].eval() != 0.0F) {
                        return args[i + 1].eval();
                    }
                }
                return args[last].eval();
            }
            case CATCH: {
                try {
                    float x = args[0].eval();
                    if (!Float.isNaN(x) && !Float.isInfinite(x)) {
                        return x;
                    }
                } catch (RuntimeException ignored) {
                    // fall through to the fallback value
                }
                return args[1].eval();
            }
            case WRAPDEG:
                return wrapDegrees(args[0].eval());
            case WRAPRAD:
                return wrapRadians(args[0].eval());
            case DEGDIFF:
                return Math.abs(wrapDegrees(args[1].eval() - args[0].eval()));
            case RADDIFF:
                return Math.abs(wrapRadians(args[1].eval() - args[0].eval()));
            case KEYFRAME:
                return keyframe(args, false);
            case KEYFRAMELOOP:
                return keyframe(args, true);
            case CATMULLROM:
                return catmullRom(args[0].eval(), args[1].eval(), args[2].eval(), args[3].eval(), args[4].eval());
            case HERMITE: {
                float t = args[0].eval();
                float t2 = t * t;
                float t3 = t2 * t;
                return (2 * t3 - 3 * t2 + 1) * args[1].eval() + (t3 - 2 * t2 + t) * args[3].eval()
                        + (-2 * t3 + 3 * t2) * args[2].eval() + (t3 - t2) * args[4].eval();
            }
            case CUBICBEZIER: {
                float t = args[0].eval();
                float u = 1.0F - t;
                return u * u * u * args[1].eval() + 3 * u * u * t * args[2].eval()
                        + 3 * u * t * t * args[3].eval() + t * t * t * args[4].eval();
            }
            case QUADBEZIER: {
                float t = args[0].eval();
                float u = 1.0F - t;
                return u * u * args[1].eval() + 2 * u * t * args[2].eval() + t * t * args[3].eval();
            }
            default:
                return ease(args[0].eval(), args[1].eval(), args[2].eval());
        }
    }

    /** {@code start + (end - start) * curve(t)} for the easing functions. */
    private float ease(float t, float start, float end) {
        return start + (end - start) * curve(t);
    }

    private float curve(float t) {
        switch (this) {
            case EASEIN:
            case EASEINSINE:
                return 1.0F - (float) Math.cos(t * PI_F / 2.0F);
            case EASEOUT:
            case EASEOUTSINE:
                return (float) Math.sin(t * PI_F / 2.0F);
            case EASEINOUT:
            case EASEINOUTSINE:
                return -((float) Math.cos(PI_F * t) - 1.0F) / 2.0F;
            case EASEINQUAD:
                return t * t;
            case EASEOUTQUAD:
                return 1.0F - (1.0F - t) * (1.0F - t);
            case EASEINOUTQUAD:
                return t < 0.5F ? 2 * t * t : 1.0F - pow(-2 * t + 2, 2) / 2.0F;
            case CUBICEASEIN:
            case EASEINCUBIC:
                return t * t * t;
            case CUBICEASEOUT:
            case EASEOUTCUBIC:
                return 1.0F - pow(1.0F - t, 3);
            case CUBICEASEINOUT:
            case EASEINOUTCUBIC:
                return t < 0.5F ? 4 * t * t * t : 1.0F - pow(-2 * t + 2, 3) / 2.0F;
            case EASEINQUART:
                return pow(t, 4);
            case EASEOUTQUART:
                return 1.0F - pow(1.0F - t, 4);
            case EASEINOUTQUART:
                return t < 0.5F ? 8 * pow(t, 4) : 1.0F - pow(-2 * t + 2, 4) / 2.0F;
            case EASEINQUINT:
                return pow(t, 5);
            case EASEOUTQUINT:
                return 1.0F - pow(1.0F - t, 5);
            case EASEINOUTQUINT:
                return t < 0.5F ? 16 * pow(t, 5) : 1.0F - pow(-2 * t + 2, 5) / 2.0F;
            case EASEINEXPO:
                return t <= 0.0F ? 0.0F : pow(2, 10 * t - 10);
            case EASEOUTEXPO:
                return t >= 1.0F ? 1.0F : 1.0F - pow(2, -10 * t);
            case EASEINOUTEXPO:
                if (t <= 0.0F || t >= 1.0F) {
                    return t <= 0.0F ? 0.0F : 1.0F;
                }
                return t < 0.5F ? pow(2, 20 * t - 10) / 2.0F : (2.0F - pow(2, -20 * t + 10)) / 2.0F;
            case EASEINCIRC:
                return 1.0F - (float) Math.sqrt(Math.max(0.0F, 1.0F - t * t));
            case EASEOUTCIRC:
                return (float) Math.sqrt(Math.max(0.0F, 1.0F - (t - 1) * (t - 1)));
            case EASEINOUTCIRC:
                return t < 0.5F
                        ? (1.0F - (float) Math.sqrt(Math.max(0.0F, 1.0F - 4 * t * t))) / 2.0F
                        : ((float) Math.sqrt(Math.max(0.0F, 1.0F - pow(-2 * t + 2, 2))) + 1.0F) / 2.0F;
            case EASEINELASTIC: {
                if (t <= 0.0F || t >= 1.0F) {
                    return t <= 0.0F ? 0.0F : 1.0F;
                }
                float c4 = 2 * PI_F / 3.0F;
                return -pow(2, 10 * t - 10) * (float) Math.sin((t * 10 - 10.75F) * c4);
            }
            case EASEOUTELASTIC: {
                if (t <= 0.0F || t >= 1.0F) {
                    return t <= 0.0F ? 0.0F : 1.0F;
                }
                float c4 = 2 * PI_F / 3.0F;
                return pow(2, -10 * t) * (float) Math.sin((t * 10 - 0.75F) * c4) + 1.0F;
            }
            case EASEINOUTELASTIC: {
                if (t <= 0.0F || t >= 1.0F) {
                    return t <= 0.0F ? 0.0F : 1.0F;
                }
                float c5 = 2 * PI_F / 4.5F;
                float s = (float) Math.sin((20 * t - 11.125F) * c5);
                return t < 0.5F ? -(pow(2, 20 * t - 10) * s) / 2.0F : pow(2, -20 * t + 10) * s / 2.0F + 1.0F;
            }
            case EASEINBACK: {
                float c1 = 1.70158F;
                return (c1 + 1) * t * t * t - c1 * t * t;
            }
            case EASEOUTBACK: {
                float c1 = 1.70158F;
                float u = t - 1;
                return 1.0F + (c1 + 1) * u * u * u + c1 * u * u;
            }
            case EASEINOUTBACK: {
                float c2 = 1.70158F * 1.525F;
                return t < 0.5F
                        ? (pow(2 * t, 2) * ((c2 + 1) * 2 * t - c2)) / 2.0F
                        : (pow(2 * t - 2, 2) * ((c2 + 1) * (t * 2 - 2) + c2) + 2) / 2.0F;
            }
            case EASEINBOUNCE:
                return 1.0F - bounceOut(1.0F - t);
            case EASEOUTBOUNCE:
                return bounceOut(t);
            case EASEINOUTBOUNCE:
                return t < 0.5F ? (1.0F - bounceOut(1.0F - 2 * t)) / 2.0F : (1.0F + bounceOut(2 * t - 1)) / 2.0F;
            default:
                throw new IllegalStateException("Function " + functionName + " is not an easing function");
        }
    }

    private static float bounceOut(float t) {
        float n1 = 7.5625F;
        float d1 = 2.75F;
        if (t < 1 / d1) {
            return n1 * t * t;
        } else if (t < 2 / d1) {
            t -= 1.5F / d1;
            return n1 * t * t + 0.75F;
        } else if (t < 2.5F / d1) {
            t -= 2.25F / d1;
            return n1 * t * t + 0.9375F;
        }
        t -= 2.625F / d1;
        return n1 * t * t + 0.984375F;
    }

    /**
     * Catmull-Rom through the frames {@code args[1..]}, frame {@code i} at {@code k = i}. Holds the
     * end frames outside the range, or wraps around for the looping form.
     */
    private static float keyframe(Expression[] args, boolean loop) {
        int count = args.length - 1;
        float k = args[0].eval();
        int base = (int) Math.floor(k);
        if (!loop) {
            if (base >= count - 1) {
                return args[count].eval();
            }
            if (base <= 0) {
                return args[1].eval();
            }
        }
        float t = frac(k);
        return catmullRom(t, frame(args, base - 1, count, loop), frame(args, base, count, loop),
                frame(args, base + 1, count, loop), frame(args, base + 2, count, loop));
    }

    private static float frame(Expression[] args, int index, int count, boolean loop) {
        int i = loop ? ((index % count) + count) % count : Math.max(0, Math.min(count - 1, index));
        return args[i + 1].eval();
    }

    /** Catmull-Rom spline between {@code p1} and {@code p2} with neighbours {@code p0} and {@code p3}. */
    private static float catmullRom(float t, float p0, float p1, float p2, float p3) {
        return 0.5F * (2 * p1 + (p2 - p0) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t
                + (3 * p1 - p0 - 3 * p2 + p3) * t * t * t);
    }

    private static float seeded(float seed) {
        int h = Float.floatToIntBits(seed);
        h ^= h >>> 16;
        h *= 0x7feb352d;
        h ^= h >>> 15;
        h *= 0x846ca68b;
        h ^= h >>> 16;
        return (h & 0x7fffffff) / (float) Integer.MAX_VALUE;
    }

    private static float clamp(float x, float lo, float hi) {
        return x < lo ? lo : (x > hi ? hi : x);
    }

    private static float lerp(float t, float a, float b) {
        return a + t * (b - a);
    }

    private static float frac(float x) {
        return x - (float) Math.floor(x);
    }

    private static float pow(float x, float y) {
        return (float) Math.pow(x, y);
    }

    private static float bool(boolean value) {
        return value ? 1.0F : 0.0F;
    }

    static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360.0F;
        if (wrapped >= 180.0F) {
            wrapped -= 360.0F;
        }
        if (wrapped < -180.0F) {
            wrapped += 360.0F;
        }
        return wrapped;
    }

    private static float wrapRadians(float radians) {
        return (float) Math.toRadians(wrapDegrees((float) Math.toDegrees(radians)));
    }
}
