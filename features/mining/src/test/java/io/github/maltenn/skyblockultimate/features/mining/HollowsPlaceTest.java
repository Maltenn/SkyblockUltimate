package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.NucleusPatterns;
import org.junit.jupiter.api.Test;

class HollowsPlaceTest {
    @Test
    void aliasesRoundTripThroughChat() {
        String[] names = {"Temple", "Divan", "Goblin Queens Den|Queen's Den|Queens Den|Goblin Queen",
                "Precursor City|Precursor|City", "Khazad-dum|Khazad", "Grotto", "Dragons Lair|Lair",
                "Corleone", "Goblin King|Yolkar", "Odawa", "Xalx", "Key Guardian"};
        for (var place : HollowsPlace.values()) {
            for (String name : (place.name + "|" + names[place.ordinal()]).split("[|]")) {
                var match = NucleusPatterns.SHARE.compiled().matcher("Party > Bob: " + name + " 512 70 512");
                assertTrue(match.matches(), name);
                assertEquals(name, match.group("place"));
                assertEquals(place, HollowsPlace.byName(name.toUpperCase(java.util.Locale.ROOT)).orElseThrow());
            }
        }
        assertTrue(HollowsPlace.byName("of").isEmpty());
    }
}
