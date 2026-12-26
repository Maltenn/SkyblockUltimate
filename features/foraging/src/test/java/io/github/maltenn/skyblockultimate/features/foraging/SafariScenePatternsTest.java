package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class SafariScenePatternsTest {
    @Test void wholeLinesOfTheGameOnly() {
        for (var pattern : SafariScenePatterns.ALL) {
            for (String example : pattern.examples()) {
                for (String typed : List.of("Finch: ", "[MVP+] Finch: ", "Party > [VIP] Finch: ", "From Finch: ")) {
                    assertFalse(pattern.compiled().matcher(typed + example).matches(), typed + example);
                }
                assertTrue(pattern.compiled().matcher("\uE087 " + example).matches(), example);
            }
        }
    }

    @Test void readsBothHalvesOfATrade() {
        var offers = SafariScenePatterns.OFFER.examples().stream().map(line -> {
            var match = SafariScenePatterns.OFFER.compiled().matcher(line);
            assertTrue(match.matches());
            return match.group("npc") + "=" + match.group("name");
        }).toList();
        assertEquals(List.of("Hunter Billy=Snoozle", "Hunter Dennis=Mantis Shrimp", "Hunter Harry=Gemzie",
                "Huntress Melissa=Macaw"), offers);
        var prices = SafariScenePatterns.PRICE.examples().stream().map(line -> {
            var match = SafariScenePatterns.PRICE.compiled().matcher(line);
            assertTrue(match.matches());
            return match.group("npc") + "=" + match.group("name");
        }).toList();
        assertEquals(List.of("Hunter Billy=Bag of Seeds", "Hunter Harry=Shining Coin", "Huntress Melissa=Yogi Berry",
                "Hunter Dennis=Purple Gem"), prices);
    }

    @Test void aLootShareTakesNoTrade() {
        var taken = SafariScenePatterns.TAKEN.compiled();
        assertFalse(taken.matcher("LOOT SHARE! You received a Billygoat Shard from Finch catching a Billygoat!").matches());
        assertFalse(taken.matcher("You received a Billygoat Shard from Finch catching a Billygoat!").matches());
    }
}
