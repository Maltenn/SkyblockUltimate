package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class RewardLineTest {
    @Test void kinds() {
        var source = Optional.of("Pairs");
        assertEquals(new RewardLine.Clicks(), RewardLine.parse("3 Superpairs clicks", source));
        assertEquals(new RewardLine.Bottle("TITANIC_EXP_BOTTLE"), RewardLine.parse("Titanic Experience Bottle", source));
        for (var name : List.of("[Lvl 1] Guardian", "Guardian")) {
            assertEquals(new RewardLine.Pet("Guardian"), RewardLine.parse(name, source));
        }
        assertEquals(new RewardLine.Item("Experiment the Fish"), RewardLine.parse("Experiment the Fish", source));
        int level = 0;
        for (var n : List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")) {
            assertEquals(new RewardLine.Book("Smite", ++level, "Smite " + n), RewardLine.parse("Smite " + n, source));
        }
    }

    @Test void amounts() {
        Map.of("300,000", 300000L, "6.5k", 6500L, "131k", 131000L, "2.1M", 2100000L, "3B", 3000000000L)
                .forEach((s, n) -> assertEquals(new RewardLine.Xp(n, "Stakes"),
                        RewardLine.parse(s + " Enchanting Exp", Optional.of("Stakes"))));
    }
}
