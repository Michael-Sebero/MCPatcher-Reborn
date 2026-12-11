package com.michaelsebero.mcpatcher.cem.core.expr;

import java.util.ArrayList;
import java.util.List;

/**
 * Recursive-descent parser for the animation expression language (spec 7.2).
 *
 * <p>Precedence, lowest first: {@code ||}, {@code &&}, comparisons, {@code + -}, {@code * / %},
 * unary prefix {@code - + !}, primary. Binary operators are left-associative. Sub-trees made only
 * of constants are folded at parse time.
 */
public final class ExpressionParser {

    private final VariableResolver variables;
    private final TimeSource timeSource;

    public ExpressionParser(VariableResolver variables, TimeSource timeSource) {
        this.variables = variables;
        this.timeSource = timeSource;
    }

    public Expression parse(String source) throws ExpressionException {
        List<Token> tokens = Tokenizer.tokenize(source);
        if (tokens.isEmpty()) {
            throw new ExpressionException("Empty expression");
        }
        Cursor cursor = new Cursor(tokens);
        Expression result = parseOr(cursor);
        if (cursor.hasMore()) {
            throw new ExpressionException("Unexpected token " + cursor.peek());
        }
        return result;
    }

    private Expression parseOr(Cursor cursor) throws ExpressionException {
        Expression left = parseAnd(cursor);
        while (cursor.peekOperator("||")) {
            cursor.next();
            left = binary(Nodes.BinaryOperator.OR, left, parseAnd(cursor));
        }
        return left;
    }

    private Expression parseAnd(Cursor cursor) throws ExpressionException {
        Expression left = parseComparison(cursor);
        while (cursor.peekOperator("&&")) {
            cursor.next();
            left = binary(Nodes.BinaryOperator.AND, left, parseComparison(cursor));
        }
        return left;
    }

    private Expression parseComparison(Cursor cursor) throws ExpressionException {
        Expression left = parseAdditive(cursor);
        while (true) {
            Nodes.BinaryOperator operator = comparisonOperator(cursor.peek());
            if (operator == null) {
                return left;
            }
            cursor.next();
            left = binary(operator, left, parseAdditive(cursor));
        }
    }

    private static Nodes.BinaryOperator comparisonOperator(Token token) {
        if (token == null || token.type != Token.Type.OPERATOR) {
            return null;
        }
        switch (token.text) {
            case "<":
                return Nodes.BinaryOperator.LESS;
            case ">":
                return Nodes.BinaryOperator.GREATER;
            case "<=":
                return Nodes.BinaryOperator.LESS_EQUAL;
            case ">=":
                return Nodes.BinaryOperator.GREATER_EQUAL;
            case "==":
                return Nodes.BinaryOperator.EQUAL;
            case "!=":
                return Nodes.BinaryOperator.NOT_EQUAL;
            default:
                return null;
        }
    }

    private Expression parseAdditive(Cursor cursor) throws ExpressionException {
        Expression left = parseMultiplicative(cursor);
        while (true) {
            if (cursor.peekOperator("+")) {
                cursor.next();
                left = binary(Nodes.BinaryOperator.ADD, left, parseMultiplicative(cursor));
            } else if (cursor.peekOperator("-")) {
                cursor.next();
                left = binary(Nodes.BinaryOperator.SUBTRACT, left, parseMultiplicative(cursor));
            } else {
                return left;
            }
        }
    }

    private Expression parseMultiplicative(Cursor cursor) throws ExpressionException {
        Expression left = parseUnary(cursor);
        while (true) {
            Nodes.BinaryOperator operator;
            if (cursor.peekOperator("*")) {
                operator = Nodes.BinaryOperator.MULTIPLY;
            } else if (cursor.peekOperator("/")) {
                operator = Nodes.BinaryOperator.DIVIDE;
            } else if (cursor.peekOperator("%")) {
                operator = Nodes.BinaryOperator.REMAINDER;
            } else {
                return left;
            }
            cursor.next();
            left = binary(operator, left, parseUnary(cursor));
        }
    }

    private Expression parseUnary(Cursor cursor) throws ExpressionException {
        if (cursor.peekOperator("-")) {
            cursor.next();
            Expression operand = parseUnary(cursor);
            return fold(new Nodes.Negate(operand), allConstant(operand));
        }
        if (cursor.peekOperator("+")) {
            cursor.next();
            return parseUnary(cursor);
        }
        if (cursor.peekOperator("!")) {
            cursor.next();
            Expression operand = parseUnary(cursor);
            return fold(new Nodes.Not(operand), allConstant(operand));
        }
        return parsePrimary(cursor);
    }

    private Expression parsePrimary(Cursor cursor) throws ExpressionException {
        Token token = cursor.next();
        if (token == null) {
            throw new ExpressionException("Missing operand at end of expression");
        }
        switch (token.type) {
            case NUMBER:
                return new Nodes.Constant(token.number);
            case OPEN_PAREN: {
                Expression inner = parseOr(cursor);
                cursor.expect(Token.Type.CLOSE_PAREN, "')'");
                return inner;
            }
            case IDENTIFIER:
                return parseIdentifier(token, cursor);
            default:
                throw new ExpressionException("Missing operand before token " + token);
        }
    }

    private Expression parseIdentifier(Token name, Cursor cursor) throws ExpressionException {
        MathFunction function = MathFunction.byName(name.text);
        Token next = cursor.peek();
        if (next != null && next.type == Token.Type.OPEN_PAREN) {
            if (function == null) {
                throw new ExpressionException("Unknown function '" + name.text + "'");
            }
            cursor.next();
            return call(function, parseArguments(cursor));
        }
        if (function != null && function.acceptsArgumentCount(0)) {
            return call(function, new Expression[0]);
        }
        FloatVariable variable = variables.resolve(name.text);
        if (variable == null) {
            throw new ExpressionException("Unknown variable '" + name.text + "'");
        }
        return new Nodes.Variable(variable);
    }

    /** Parses the argument list after an already consumed {@code (}, including the closing {@code )}. */
    private Expression[] parseArguments(Cursor cursor) throws ExpressionException {
        List<Expression> args = new ArrayList<>();
        Token next = cursor.peek();
        if (next != null && next.type == Token.Type.CLOSE_PAREN) {
            cursor.next();
            return new Expression[0];
        }
        args.add(parseOr(cursor));
        while (true) {
            Token separator = cursor.next();
            if (separator == null) {
                throw new ExpressionException("Missing ')' at end of expression");
            }
            if (separator.type == Token.Type.CLOSE_PAREN) {
                return args.toArray(new Expression[0]);
            }
            if (separator.type != Token.Type.COMMA) {
                throw new ExpressionException("Expected ',' or ')' but found " + separator);
            }
            args.add(parseOr(cursor));
        }
    }

    private Expression call(MathFunction function, Expression[] args) throws ExpressionException {
        if (!function.acceptsArgumentCount(args.length)) {
            throw new ExpressionException("Function '" + function.functionName + "' expects "
                    + function.describeArity() + " but got " + args.length);
        }
        switch (function) {
            case TIME:
                return new Nodes.Time(timeSource);
            case IF:
            case IFB:
                return fold(new Nodes.If(args), allConstant(args));
            default:
                return fold(new Nodes.Call(function, args), function.isPure() && allConstant(args));
        }
    }

    private static Expression binary(Nodes.BinaryOperator operator, Expression left, Expression right) {
        return fold(new Nodes.Binary(operator, left, right), allConstant(left, right));
    }

    private static Expression fold(Expression node, boolean constantInputs) {
        if (!constantInputs) {
            return node;
        }
        return new Nodes.Constant(node.eval());
    }

    private static boolean allConstant(Expression... expressions) {
        for (Expression expression : expressions) {
            if (!(expression instanceof Nodes.Constant)) {
                return false;
            }
        }
        return true;
    }

    /** Position within the token list of one parse call. */
    private static final class Cursor {
        private final List<Token> tokens;
        private int index;

        Cursor(List<Token> tokens) {
            this.tokens = tokens;
        }

        boolean hasMore() {
            return index < tokens.size();
        }

        Token peek() {
            return hasMore() ? tokens.get(index) : null;
        }

        boolean peekOperator(String symbol) {
            Token token = peek();
            return token != null && token.is(Token.Type.OPERATOR, symbol);
        }

        Token next() {
            return hasMore() ? tokens.get(index++) : null;
        }

        void expect(Token.Type type, String description) throws ExpressionException {
            Token token = next();
            if (token == null) {
                throw new ExpressionException("Missing " + description + " at end of expression");
            }
            if (token.type != type) {
                throw new ExpressionException("Expected " + description + " but found " + token);
            }
        }
    }
}
