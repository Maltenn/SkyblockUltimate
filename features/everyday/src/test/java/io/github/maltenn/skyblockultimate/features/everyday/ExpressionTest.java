package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class ExpressionTest {
    private static void value(String input, double expected) {
        var result = Expression.evaluate(input, OptionalDouble.empty());
        assertEquals(expected, assertInstanceOf(Expression.Value.class, result, input).value(), 1e-9, input);
    }

    private static void failure(String input, String reason, int position) {
        assertEquals(new Expression.Failure(reason, position), Expression.evaluate(input, OptionalDouble.empty()), input);
    }

    @Test
    void quantitiesAndExponents() {
        value("1,250,000", 1250000);
        value("1_250_000", 1250000);
        value("12_3.4_5", 123.45);
        value(".5K", 500);
        value("1.5k*2", 3000);
        assertEquals(new Expression.Value(1001), Expression.evaluate("1.001k", OptionalDouble.empty()));
        value("3s+12", 204);
        value("10S/4", 160);
        value("1T+2b+3M", 1_002_003_000_000L);
        value("2e", 320);
        value("1e6", 1000000);
        value("2e+3", 2000);
        value("2E-3", .002);
        value("2E +3", 323);
        value("1".repeat(256), Double.parseDouble("1".repeat(256)));
    }

    @Test
    void precedenceAndProducts() {
        value("2x3", 6);
        value("2 X 3", 6);
        value("2 × 3", 6);
        value("6÷4", 1.5);
        value("-2^2", -4);
        value("(-2)^2", 4);
        value("2^-2", .25);
        value("2^3^2", 512);
        value("2(3+4)", 14);
        value(" (2+1) (+4-2*3) ", -6);
        value("(".repeat(32) + "1" + ")".repeat(32), 1);
    }

    @Test
    void percentagesAndAnswer() {
        value("5m - 10%", 4500000);
        value("5m + 10% ", 5500000);
        value("15% of 2m", 300000);
        value("15% OF 200", 30);
        value("200 * 15%", 30);
        value("50%", .5);
        assertEquals(new Expression.Value(29), Expression.evaluate("29% of 100", OptionalDouble.empty()));
        assertEquals(new Expression.Value(29), Expression.evaluate("100*29%", OptionalDouble.empty()));
        value("100 + 10% + 10%", 121);
        value("100 - 10% * 2", 99.8);
        assertEquals(new Expression.Value(42), Expression.evaluate("AnS*2", OptionalDouble.of(21)));
        failure("ans*2", "ans needs an earlier answer", 0);
    }

    @Test
    void diagnosticsReferToOriginalOffsets() {
        failure("1,25", "a comma is in the wrong place", 1);
        failure("1234,000", "a comma is in the wrong place", 4);
        failure("1,250,00", "a comma is in the wrong place", 5);
        failure("1__2", "unexpected '_'", 1);
        failure("1kk", "unexpected 'k'", 2);
        failure("2 +", "a number is missing", 3);
        failure("(1+2", "a ) is missing", 4);
        failure("1+2)", "unexpected ')'", 3);
        failure("1/0", "nothing can be divided by 0", 1);
        failure("1e999", "the number is too large", 0);
        failure("(-1)^.5", "the number is too large", 4);
        failure("abc", "unexpected 'a'", 0);
        failure(" x2", "unexpected 'x'", 1);
        failure("(".repeat(33) + "1" + ")".repeat(33), "too many brackets", 32);
        failure("1".repeat(257), "the sum is too long", 256);
        failure("2 + ,", "unexpected ','", 4);
    }

    @Test
    void functionsAndPurse() {
        value("sqrt(16)", 4);
        value("2 sqrt (16)^2".replace("2 ", "2*"), 32);
        value("FLOOR(2.7)+ceil(2.1)+round(2.5)+abs(-4)", 12);
        value("log(1000)+ln(1)+sin(30)+cos(0)+tan(0)", 4.5);
        failure("sqrt 4", "expected '('", 5);
        failure("sqrt(-1)", "root of a negative", 4);
        failure("ln(0)", "log needs more than 0", 2);
        failure("purse/2", "purse not known", 0);
        assertEquals(new Expression.Value(500), Expression.evaluate("purse/2", OptionalDouble.empty(), OptionalDouble.of(1000)));
    }
}
