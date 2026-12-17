package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.AuctionPatterns;
import java.util.List;
import org.junit.jupiter.api.Test;

class GriffinPatternsTest {
    @Test
    void examplesAndCounters() {
        for (var pattern : GriffinPatterns.ALL) {
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches(), line);
        }
        var dug = GriffinPatterns.DUG;
        for (int i = 0; i < 2; i++) {
            var match = dug.compiled().matcher(dug.examples().get(i));
            assertTrue(match.matches());
            assertEquals(i == 0 ? "1" : "4", match.group("index"));
            assertEquals("4", match.group("length"));
        }
    }

    @Test
    void ignoresHubChatter() {
        for (var pattern : GriffinPatterns.ALL) {
            for (String line : List.of("Player: You dug out a Griffin Burrow! (1/4)", "Player: get a griffin",
                    "[Auction] Alex is selling a Griffin!", "You dug up a treasure chest!")) {
                assertFalse(pattern.compiled().matcher(line).matches(), line);
            }
            for (var auction : List.of(AuctionPatterns.OUTBID, AuctionPatterns.BID_PLACED,
                    AuctionPatterns.SOLD, AuctionPatterns.COLLECTED)) {
                for (String line : auction.examples()) assertFalse(pattern.compiled().matcher(line).matches(), line);
            }
        }
    }
}
