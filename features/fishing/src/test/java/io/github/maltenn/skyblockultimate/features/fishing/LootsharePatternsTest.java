package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class LootsharePatternsTest {
    @Test
    void examplesAndBoundaries() {
        for (var pattern : LootsharePatterns.ALL) {
            for (String example : pattern.examples()) {
                var match = pattern.compiled().matcher(example);
                assertTrue(match.matches(), example);
                assertFalse(match.group("player").isEmpty());
            }
        }
        for (String item : List.of("2x Birries Shards", "a catch of 1x Birries Shard", "an Alligator Shard",
                "a Titanoboa Shard", "3 Torrid Shards")) {
            assertFalse(LootsharePatterns.SHARE.compiled().matcher(
                    "LOOT SHARE! You received " + item + " for assisting Finch!").matches());
        }
        for (String call : List.of("Lootshare!", "lootshare", "loot share?", "LS", "LOOT-share here")) {
            assertTrue(LootsharePatterns.CALL.compiled().matcher("Party > Finch: " + call).matches());
        }
        for (String line : List.of("Party > Finch: als ok", "Guild > Finch: Lootshare!", "Finch: LS")) {
            assertFalse(LootsharePatterns.CALL.compiled().matcher(line).matches());
        }
    }
}
