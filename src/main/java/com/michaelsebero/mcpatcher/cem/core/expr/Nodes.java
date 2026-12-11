package com.michaelsebero.mcpatcher.cem.core.expr;

/** Expression tree node implementations. All allocation happens at parse time. */
final class Nodes {

    private Nodes() {
    }

    static float bool(boolean value) {
        return value ? 1.0F : 0.0F;
    }

    static final class Constant implements Expression {
        final float value;

        Constant(float value) {
            this.value = value;
        }

        @Override
        public float eval() {
            return value;
        }
    }

    static final class Variable implements Expression {
        private final FloatVariable variable;

        Variable(FloatVariable variable) {
            this.variable = variable;
        }

        @Override
        public float eval() {
            return variable.get();
        }
    }

    static final class Time implements Expression {
        private final TimeSource source;

        Time(TimeSource source) {
            this.source = source;
        }

        @Override
        public float eval() {
            return source.time();
        }
    }

    static final class Negate implements Expression {
        private final Expression operand;

        Negate(Expression operand) {
            this.operand = operand;
        }

        @Override
        public float eval() {
            return -operand.eval();
        }
    }

    static final class Not implements Expression {
        private final Expression operand;

        Not(Expression operand) {
            this.operand = operand;
        }

        @Override
        public float eval() {
            return bool(operand.eval() == 0.0F);
        }
    }

    enum BinaryOperator {
        OR("||"), AND("&&"),
        LESS("<"), GREATER(">"), LESS_EQUAL("<="), GREATER_EQUAL(">="), EQUAL("=="), NOT_EQUAL("!="),
        ADD("+"), SUBTRACT("-"),
        MULTIPLY("*"), DIVIDE("/"), REMAINDER("%");

        final String symbol;

        BinaryOperator(String symbol) {
            this.symbol = symbol;
        }
    }

    static final class Binary implements Expression {
        private final BinaryOperator operator;
        private final Expression left;
        private final Expression right;

        Binary(BinaryOperator operator, Expression left, Expression right) {
            this.operator = operator;
            this.left = left;
            this.right = right;
        }

        @Override
        public float eval() {
            switch (operator) {
                case OR:
                    return bool(left.eval() != 0.0F || right.eval() != 0.0F);
                case AND:
                    return bool(left.eval() != 0.0F && right.eval() != 0.0F);
                case LESS:
                    return bool(left.eval() < right.eval());
                case GREATER:
                    return bool(left.eval() > right.eval());
                case LESS_EQUAL:
                    return bool(left.eval() <= right.eval());
                case GREATER_EQUAL:
                    return bool(left.eval() >= right.eval());
                case EQUAL:
                    return bool(left.eval() == right.eval());
                case NOT_EQUAL:
                    return bool(left.eval() != right.eval());
                case ADD:
                    return left.eval() + right.eval();
                case SUBTRACT:
                    return left.eval() - right.eval();
                case MULTIPLY:
                    return left.eval() * right.eval();
                case DIVIDE:
                    return left.eval() / right.eval();
                case REMAINDER: {
                    float a = left.eval();
                    float b = right.eval();
                    return a - b * truncate(a / b);
                }
                default:
                    throw new IllegalStateException(operator.symbol);
            }
        }

        private static float truncate(float value) {
            return value < 0.0F ? (float) Math.ceil(value) : (float) Math.floor(value);
        }
    }

    static final class Call implements Expression {
        private final MathFunction function;
        private final Expression[] args;

        Call(MathFunction function, Expression[] args) {
            this.function = function;
            this.args = args;
        }

        @Override
        public float eval() {
            return function.apply(args);
        }
    }

    /** {@code if(c1, v1, c2, v2, ..., else)}; only the selected branch is evaluated. */
    static final class If implements Expression {
        private final Expression[] args;

        If(Expression[] args) {
            this.args = args;
        }

        @Override
        public float eval() {
            int last = args.length - 1;
            for (int i = 0; i < last; i += 2) {
                if (args[i].eval() != 0.0F) {
                    return args[i + 1].eval();
                }
            }
            return args[last].eval();
        }
    }
}
