package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.regex.Matcher;
import org.junit.jupiter.api.Test;

class TreasurePatternsTest {
    private Matcher reward(String line) {
        var result = TreasurePatterns.TREASURE.compiled().matcher(line);
        assertTrue(result.matches(), line);
        return result;
    }

    @Test
    void rewards() {
        for (String icon : List.of("", "\uE025 ")) {
            for (var grade : TreasureGrade.values()) {
                var pet = reward(icon + grade + " CATCH! You caught a [Lvl 1] Squid!");
                assertEquals(grade, TreasureGrade.of(pet.group("grade")));
                assertEquals("Squid", pet.group("item"));
            }
        }
        for (String coins : List.of("36,064", "133,431")) {
            var line = reward("GREAT CATCH! You caught " + coins + " Coins!");
            assertEquals(coins, line.group("count"));
            assertEquals("Coins", line.group("item"));
        }
        var fish = reward("GOOD CATCH! You caught 4x Enchanted Raw Fish!");
        assertEquals("4", fish.group("count"));
        assertEquals("Enchanted Raw Fish", fish.group("item"));
        var shard = reward("GOOD CATCH! You caught Water Snake Shard x3!");
        assertEquals("3", shard.group("suffix"));
        assertEquals("Water Snake Shard", shard.group("item"));
        assertEquals("Orb", reward("GOOD CATCH! You caught an Orb!").group("item"));
        assertEquals("Deep Sea Orb", reward("GREAT CATCH! Deep Sea Orb!").group("item"));
        assertEquals("Fish Bait", reward("GOOD CATCH! You found a Fish Bait.").group("item"));
        // Feesh ShardsCaughtPublisher.kt and FishingProfitTracker.kt lines: the U+26C3 glyph is not private-use.
        assertEquals("Shinyfish Shard", reward("\u26C3 GOOD CATCH! You caught a Shinyfish Shard!").group("item"));
        // Hypixel writes both articles (SkyHanni #6770).
        assertEquals("Shinyfish Shard", reward("\uE025 GOOD CATCH! You caught an a Shinyfish Shard!").group("item"));
        var essence = reward("\uE025 GREAT CATCH! You caught an Ice Essence x56!");
        assertEquals("Ice Essence", essence.group("item"));
        assertEquals("56", essence.group("suffix"));
        assertEquals("47,385", reward("\uE025 GOOD CATCH! You caught a 47,385 Coins!").group("count"));
        assertEquals("1,204", reward("GREAT CATCH! You caught an Ice Essence x1,204!").group("suffix"));
    }

    @Test
    void rejectsUnrelatedLines() {
        for (String line : List.of("You caught a Raw Fish!", "Party > Finch: GOOD CATCH! You found a Fish Bait.",
                "Guild > GREAT CATCH! Deep Sea Orb!", "From Finch: GOOD CATCH! Fish Bait!",
                "RARE CATCH! Fish Bait!", "TROPHY FISH! You caught Blobfish BRONZE!",
                "RARE DROP! Thunder Shard", "GOOD CATCH!", "GOOD CATCH! Fish Bait (+83 Magic Find)")) {
            assertFalse(TreasurePatterns.TREASURE.compiled().matcher(line).matches(), line);
        }
    }

    @Test
    void dyes() {
        var pattern = TreasurePatterns.DYE;
        for (String line : pattern.examples()) {
            var result = pattern.compiled().matcher(line);
            assertTrue(result.matches());
            assertTrue(line.contains(result.group("player") + " found "));
            assertEquals(line.contains("Treasure"), result.group("dye").equals("Treasure Dye"));
            assertEquals(line.contains("#") ? line.substring(line.indexOf('#') + 1, line.length() - 1)
                    : null, result.group("serial"));
        }
        assertTrue(pattern.compiled().matcher("\uE025 WOW! [MVP++] Finch found a Treasure Dye!").matches());
        assertFalse(pattern.compiled().matcher("WOW! You found a Glacite Mineshaft portal!").matches());
        assertFalse(pattern.compiled().matcher("RARE DROP! Treasure Dye").matches());
    }
}
