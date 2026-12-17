package io.github.maltenn.skyblockultimate.core.keys;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.custom.Expression;
import org.junit.jupiter.api.Test;

class KeyVariantTest {
    @Test
    void separatesOnlyTheFirstUnquotedDo() {
        assertEquals("warp hub", KeyVariant.parse("shift do /warp hub ").command());
        String condition = "area contains \"a \\\" do b\"";
        var variant = KeyVariant.parse(condition + " do /say do this");
        assertEquals(condition, variant.condition().source());
        assertEquals("say do this", variant.command());
    }

    @Test
    void reportsInvalidInput() {
        assertEquals("write: <condition> do <command>", error("shift"));
        assertEquals("the command is empty", error("shift do / "));
        assertEquals("commands are at most 256 characters", error("shift do " + "x".repeat(257)));
        assertEquals(256, KeyVariant.parse("shift do /" + "x".repeat(256)).command().length());
        for (String invalid : new String[]{"\n", "\r", "\t", "§", "\u2028"}) {
            assertTrue(error("shift do pv" + invalid).contains("line breaks"));
        }
        assertEquals(assertThrows(IllegalArgumentException.class, () -> Expression.parse("a ==")).getMessage(),
                error("a == do pv"));
    }

    private String error(String spec) {
        return assertThrows(IllegalArgumentException.class, () -> KeyVariant.parse(spec)).getMessage();
    }
}
