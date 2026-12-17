package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class OrderPatternsTest {
    @Test
    void examplesAndExclusiveChatRoutes() {
        for (var pattern : OrderPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches());
                for (var route : OrderPatterns.CHAT) {
                    assertEquals(route == pattern, route.compiled().matcher(example).matches(), example);
                }
            }
        }
        for (String line : List.of("[Bazaar] Submitting buy order...", "[Bazaar] Claiming order...",
                "[Auction] Your Buy Order for 3x Wheat was filled!")) {
            assertTrue(OrderPatterns.CHAT.stream().noneMatch(p -> p.compiled().matcher(line).matches()));
        }
    }

    @Test
    void roundedAndPlain() {
        var match = OrderPatterns.FILLED.compiled().matcher("Filled: 1.2k/2.1M (0.1%)");
        assertTrue(match.matches());
        assertNull(match.group("full"));
        assertEquals(1200, OrderPatterns.number(match.group("filled")));
        assertEquals(2100000, OrderPatterns.number(match.group("total")));
        assertTrue(match.reset("Filled: 23/23 (100%)").matches());
        assertEquals("100", match.group("full"));
        assertEquals(0, OrderPatterns.number("bad"));
    }
}
