package io.github.maltenn.skyblockultimate.core.custom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class ExpressionTest {
    private static final Function<String, Object> VALUES = Map.<String, Object>of(
            "skyblock.purse", 1_500_000L, "skyblock.area", "Hub", "skill.last", "Farming",
            "event.dark_auction.active", false, "rate", 12.5)::get;

    private static boolean test(String source) {
        return Expression.parse(source).test(VALUES);
    }

    @Test
    void comparesNumbersTextAndBooleans() {
        assertTrue(test("skyblock.purse > 1000000"));
        assertTrue(test("skyblock.purse >= 1_500_000"));
        assertFalse(test("skyblock.purse < 1000"));
        assertTrue(test("skyblock.area == \"hub\""), "text compares without case");
        assertTrue(test("skyblock.area != \"Garden\""));
        assertTrue(test("skill.last contains \"farm\""));
        assertTrue(test("not event.dark_auction.active"));
        assertTrue(test("rate > -1 and rate < 13"));
    }

    @Test
    void combinesWithAndOrNotAndBrackets() {
        assertTrue(test("skyblock.area == \"Garden\" or skyblock.purse > 1000"));
        assertFalse(test("skyblock.area == \"Garden\" and skyblock.purse > 1000"));
        assertTrue(test("not (skyblock.area == \"Garden\" and skyblock.purse > 1000)"));
        assertTrue(test("true and (false or true)"));
    }

    @Test
    void missingValuesAreFalse() {
        assertFalse(test("unknown.value"));
        assertFalse(test("unknown.value > 0"));
        assertFalse(test("unknown.value == 0"));
        assertTrue(test("unknown.value != 0"));
        assertTrue(test("not unknown.value"));
    }

    @Test
    void rejectsBadInputWithAMessage() {
        assertEquals("use '==' or '!=' in conditions, not '='",
                assertThrows(IllegalArgumentException.class, () -> Expression.parse("a = 1")).getMessage());
        assertThrows(IllegalArgumentException.class, () -> Expression.parse("(a > 1"));
        assertThrows(IllegalArgumentException.class, () -> Expression.parse("a >"));
        assertThrows(IllegalArgumentException.class, () -> Expression.parse("\"open"));
        assertThrows(IllegalArgumentException.class, () -> Expression.parse("a > 1 b"));
        assertThrows(IllegalArgumentException.class, () -> Expression.parse("(".repeat(40) + "a" + ")".repeat(40)));
        assertThrows(IllegalArgumentException.class, () -> Expression.parse("a".repeat(501)));
    }
}
