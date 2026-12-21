package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class BazaarLimitPatternsTest {
    @Test
    void onlyOwnCompletedTrades() {
        var instant = BazaarLimitPatterns.INSTANT;
        for (var pattern : List.of(instant, OrderPatterns.SETUP)) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches(), example);
            for (var ignored : List.of(OrderPatterns.FLIP, OrderPatterns.BUY_CANCEL, OrderPatterns.SELL_CANCEL,
                    OrderPatterns.BUY_CLAIM, OrderPatterns.SELL_CLAIM)) {
                for (String example : ignored.examples()) assertFalse(pattern.compiled().matcher(example).matches(), example);
            }
            for (String line : List.of("[Bazaar] Executing instant buy...",
                    "[MVP+] Alex: [Bazaar] Bought 1x Coal for 4.2 coins!",
                    "Party > Bob: [Bazaar] Buy Order Setup! 1x Coal for 4.4 coins.",
                    "[Bazaar] Sold 1x Coal for 4.2 coins! extra")) {
                assertFalse(pattern.compiled().matcher(line).matches(), line);
            }
        }
        for (String end : List.of(".", "!", "")) {
            var match = instant.compiled().matcher("[Bazaar] Bought 1,234x Small Storage for 4.8M coins" + end);
            assertTrue(match.matches());
            assertEquals("Bought", match.group("kind"));
            assertEquals("Small Storage", match.group("item"));
            assertEquals(1234, OrderPatterns.number(match.group("amount")));
            assertEquals(4800000, OrderPatterns.number(match.group("coins")));
        }
    }
}
