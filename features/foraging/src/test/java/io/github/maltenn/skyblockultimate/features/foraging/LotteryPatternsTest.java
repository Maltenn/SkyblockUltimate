package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class LotteryPatternsTest {
    @Test void examplesAndWholeLines() {
        for (var p : List.of(LotteryPatterns.HEADER, LotteryPatterns.BUFF, LotteryPatterns.CURRENT,
                LotteryPatterns.BULLET, LotteryPatterns.LOTTERY, LotteryPatterns.BEEKEEPER)) {
            for (String text : p.examples()) {
                assertTrue(p.compiled().matcher(text).matches());
                assertFalse(p.compiled().matcher("Player: " + text).matches());
            }
        }
        for (String line : List.of("Gain +50☘ Mining Fortune.", "Gain +50☘ Foraging Fortune.",
                "Gain +100⸕ Mining Speed.", "Gain +10 Sweep. extra"))
            assertEquals(DailyRoll.EMPTY, LotteryPatterns.parse(line, 1));
    }

    @Test void amountsAndIcons() {
        assertEquals(List.of("sweep", "mangrove", "fig", "helix", "sweep"),
                LotteryPatterns.LOTTERY.examples().stream().map(s -> LotteryPatterns.parse(s, 1).kind()).toList());
        assertEquals(List.of("refill", "critter_speed", "honeycomb", "second_critter"),
                LotteryPatterns.BEEKEEPER.examples().stream().map(s -> LotteryPatterns.parse(s, 1).kind()).toList());
        for (String icon : List.of("", " ☘", "\uE054", " \uE054")) {
            assertEquals("+1,250 Fig Fortune", LotteryPatterns.parse("Gain +1,250" + icon + " Fig Fortune.", 1).text());
            assertEquals("Critters 8.5% faster", LotteryPatterns.parse(
                    "Trees lathered with Honeycomb attract" + icon + " Critters 8.5% faster.", 1).text());
            assertEquals("30% second Critter", LotteryPatterns.parse(
                    "Trees lathered with Honeycomb have a 30% chance to attract a second" + icon + " Critter.", 1).text());
        }
        assertEquals("+5% Sweep", LotteryPatterns.parse("Gain +5% ∮ Sweep.", 1).text());
        assertEquals("+1.2M Sweep", LotteryPatterns.parse("Gain +1.2M Sweep.", 1).text());
        assertEquals("+12k Sweep", LotteryPatterns.parse("Gain +12k Sweep.", 1).text());
    }
}
