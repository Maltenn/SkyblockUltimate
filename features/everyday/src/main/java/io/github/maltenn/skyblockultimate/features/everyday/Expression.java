package io.github.maltenn.skyblockultimate.features.everyday;

import java.math.BigDecimal;
import java.util.OptionalDouble;

/** A bounded expression reader. The cursor always points into the original, untrimmed text. */
final class Expression {
    sealed interface Result permits Value, Failure {}
    record Value(double value) implements Result {}
    record Failure(String reason, int position) implements Result {}

    private final String text;
    private final OptionalDouble ans;
    private int cursor;
    private int depth;
    private int percentEnd = -1;

    private Expression(String text, OptionalDouble ans) {
        this.text = text;
        this.ans = ans;
    }

    static Result evaluate(String text, OptionalDouble ans) {
        if (text.length() > 256) return new Failure("the sum is too long", 256);
        Expression reader = new Expression(text, ans);
        try {
            double value = reader.sum();
            reader.spaces();
            if (reader.cursor != text.length()) throw reader.unexpected();
            return new Value(value);
        } catch (Invalid error) {
            return error.failure;
        }
    }

    private double sum() {
        double value = product();
        while (true) {
            spaces();
            int at = cursor;
            boolean subtract = take('-');
            if (!subtract && !take('+')) return value;
            double right = product();
            if (percentEnd == cursor) right = percentageProduct(value, right);
            value = finite(subtract ? value - right : value + right, at);
        }
    }

    private double product() {
        double value = unary();
        while (true) {
            spaces();
            int at = cursor;
            boolean leftPercent = percentEnd == cursor;
            boolean divide = take('/') || take('÷');
            if (!divide && !take('*') && !take('x') && !take('X') && !take('×')
                    && !(leftPercent && word("of"))
                    && !(peek() == '(' && followsNumberOrGroup())) return value;
            double right = unary();
            if (divide && right == 0) throw new Invalid("nothing can be divided by 0", at);
            if (divide) value = finite(value / right, at);
            else if (leftPercent || percentEnd == cursor) value = finite(percentageProduct(value, right), at);
            else value = finite(value * right, at);
        }
    }

    // Binary 0.29 * 100 falls just below 29 and would put 28 on a round-down sign.
    private static double percentageProduct(double left, double right) {
        return BigDecimal.valueOf(left).multiply(BigDecimal.valueOf(right)).doubleValue();
    }

    private boolean followsNumberOrGroup() {
        int i = cursor - 1;
        while (i >= 0 && Character.isWhitespace(text.charAt(i))) i--;
        return i >= 0 && (digit(i) || ").kKmMbBtTsSeE".indexOf(text.charAt(i)) >= 0);
    }

    private double unary() {
        spaces();
        if (take('-')) return -unary();
        if (take('+')) return unary();
        double value = atom();
        spaces();
        if (take('%')) {
            value /= 100;
            spaces();
            percentEnd = cursor;
        }
        int at = cursor;
        if (take('^')) value = finite(Math.pow(value, unary()), at);
        return value;
    }

    private double atom() {
        int start = cursor;
        if (take('(')) {
            if (++depth > 32) throw new Invalid("too many brackets", start);
            double value = sum();
            spaces();
            if (!take(')')) {
                if (cursor < text.length()) throw unexpected();
                throw new Invalid("a ) is missing", cursor);
            }
            depth--;
            return value;
        }
        if (word("ans")) {
            if (ans.isEmpty()) throw new Invalid("ans needs an earlier answer", start);
            return finite(ans.getAsDouble(), start);
        }
        if (!digit(cursor) && !(peek() == '.' && digit(cursor + 1))) throw unexpected();
        return number();
    }

    private double number() {
        int start = cursor;
        int group = digits();
        while (peek() == ',') {
            int comma = cursor++;
            if (group > 3 || digits() != 3) throw new Invalid("a comma is in the wrong place", comma);
        }
        if (take('.')) digits();
        if (peek() == 'e' || peek() == 'E') {
            int exponent = cursor + 1;
            if (exponent < text.length() && "+-".indexOf(text.charAt(exponent)) >= 0) exponent++;
            if (digit(exponent)) {
                cursor = exponent;
                digits();
            }
        }
        String literal = text.substring(start, cursor).replace(",", "").replace("_", "");
        double scale = switch (Character.toLowerCase(peek())) {
            case 'k' -> 1e3;
            case 'm' -> 1e6;
            case 'b' -> 1e9;
            case 't' -> 1e12;
            case 's' -> 64;
            case 'e' -> 160;
            default -> 1;
        };
        if (scale != 1) cursor++;
        // Scale in decimal first so rounding down 1.001k on a sign still gives 1001.
        if (scale == 1) return finite(Double.parseDouble(literal), start);
        try {
            return finite(new BigDecimal(literal).multiply(BigDecimal.valueOf((long) scale)).doubleValue(), start);
        } catch (NumberFormatException e) {
            throw new Invalid("the number is too large", start);
        }
    }

    private int digits() {
        int count = 0;
        while (digit(cursor)) {
            count++;
            cursor++;
            if (peek() == '_' && digit(cursor + 1)) cursor++;
        }
        return count;
    }

    private boolean digit(int i) {
        return i < text.length() && text.charAt(i) >= '0' && text.charAt(i) <= '9';
    }

    private void spaces() {
        while (Character.isWhitespace(peek())) cursor++;
    }

    private char peek() {
        return cursor < text.length() ? text.charAt(cursor) : '\0';
    }

    private boolean take(char token) {
        if (peek() != token) return false;
        cursor++;
        return true;
    }

    private boolean word(String token) {
        if (!text.regionMatches(true, cursor, token, 0, token.length())) return false;
        cursor += token.length();
        return true;
    }

    private static double finite(double value, int at) {
        if (!Double.isFinite(value)) throw new Invalid("the number is too large", at);
        return value;
    }

    private Invalid unexpected() {
        return new Invalid(cursor == text.length() ? "a number is missing" : "unexpected '" + peek() + "'", cursor);
    }

    /** An incomplete expression is normal while typing. Unwind without filling in a stack trace. */
    private static final class Invalid extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private final transient Failure failure;

        Invalid(String reason, int at) {
            super(reason, null, false, false);
            failure = new Failure(reason, at);
        }
    }
}
