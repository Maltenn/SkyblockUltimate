package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.StonksPatterns;
import java.util.List;
import org.junit.jupiter.api.Test;

class StonksPatternsTest {
    @Test
    void wholeLines() {
        for (var p : StonksPatterns.ALL) {
            for (String example : p.examples()) assertTrue(p.compiled().matcher(example).matches(), example);
            for (String bad : List.of("Alice: Successfully placed your Stonk bid of 2,000,002 Coins!",
                    "Party > Bob: Successfully increased your Stonk bid by 200,000 Coins!",
                    "Stock of Stonks", "Your current bid: soon", "Auction ends in ")) {
                assertFalse(p.compiled().matcher(bad).matches(), bad);
            }
        }
    }
}
