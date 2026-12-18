package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.garden.PestLootPatterns.*;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.util.List;
import org.junit.jupiter.api.Test;

class PestLootPatternsTest {
    @Test void examplesAndGroups() {
        for (var key : ALL) for (String line : key.examples()) assertTrue(key.compiled().matcher(line).matches());
        var loot = LOOT.compiled().matcher(LOOT.examples().get(2));
        assertTrue(loot.matches());
        assertEquals("64", loot.group("amount"));
        assertEquals("Enchanted Sugar", loot.group("item"));
        assertEquals("Mosquito", loot.group("pest"));
        var rare = RARE.compiled().matcher(RARE.examples().getFirst());
        assertTrue(rare.matches());
        assertEquals("9", rare.group("amount"));
        assertEquals("Mutant Nether Wart", rare.group("item"));
        assertTrue(rare.reset("PET DROP! Slug (+78)").matches());
        assertEquals("PET", rare.group("kind"));
        assertEquals("Slug", rare.group("item"));
        assertTrue(rare.reset("RARE DROP! Not Just a Pest Vinyl (Cocoaleech)").matches());
        assertEquals("Not Just a Pest Vinyl", rare.group("item"));
        assertNull(rare.group("bonus"));
    }

    @Test void variantsAwaitingRecording() {
        var line = LOOT.compiled().matcher("You received 5x Enchanted Melon for killing an Earthworm!");
        assertTrue(line.matches());
        assertTrue(line.reset("You received 1x Dung for killing a Field Mouse!").matches());
        assertEquals("Field Mouse", line.group("pest"));
        String big = "You received 1,024x Dung for killing a Field Mouse!";
        assertTrue(line.reset(big).matches());
        assertEquals(1024, new TextMatch(LOOT, big, line).number("amount"));
        for (String icon : List.of("☘", "\uE02B")) {
            assertTrue(RARE.compiled().matcher("RARE DROP! DynaMITES Vinyl (+130" + icon + ")").matches());
        }
    }

    @Test void unrelatedOrIncomplete() {
        for (String line : List.of("RARE CROP! Cane Knot (+139.5)",
                "RARE DROP! Enchanted Book (+208% ✯ Magic Find)", "RARE DROP! Enchanted Book",
                "[MVP+] Someone: " + LOOT.examples().getFirst(),
                "You received 7x Enchanted Potato for killing a Locust",
                "You received x Enchanted Potato for killing a Locust!")) {
            for (var key : ALL) assertFalse(key.compiled().matcher(line).matches(), line);
        }
    }
}
