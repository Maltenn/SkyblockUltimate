package io.github.maltenn.skyblockultimate.api.skyblock;

import static io.github.maltenn.skyblockultimate.api.skyblock.DropOdds.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.DropOdds.Luck;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DropOddsTest {
    @Test void meterKnowsTheSameProductUnderBothCatalogs() {
        var book = RngMeter.EMPTY.select("Enchanted Book (Smite VI)", "ENCHANTED_BOOK", 300, 500);
        assertTrue(book.chosen("SMITE;6", "Smite VI"));
        assertTrue(book.chosen("ENCHANTMENT_SMITE_6", "Smite VI"));
        assertFalse(book.chosen("ENCHANTMENT_SMITE_7", "Smite VII"));
        assertTrue(RngMeter.EMPTY.select("Snake Rune I", "", 30, 50).chosen("SNAKE_RUNE;1", "◆ Snake Rune I"));
        assertTrue(RngMeter.EMPTY.select("Paragon Shard", "", 30, 50).chosen("SHARD_PARAGON", "Paragon"));
        assertFalse(RngMeter.EMPTY.select("Scythe Blade", "WARDEN_HEART", 30, 50).chosen("SCYTHE_BLADE", "Scythe Blade"));
    }

    @Test void magicFindMultipliesUpToItsCap() {
        assertEquals(2.5, factor(150));
        assertEquals(6, factor(500));
        assertEquals(6, factor(900), "900 was the cap before patch 0.27.3");
        assertEquals(1, factor(-10));
        assertEquals(.0025, chance(.001, 150), 1e-12);
        assertEquals(2.5, copies(1, 150), "a certain drop comes twice, and half the time once more");
        assertEquals(1, chance(1, 150));
    }

    @Test void aSlayerDropSaysWhatItAsksFor() {
        var three = new PlayerProgress(Map.of(), Set.of(), Map.of("Zombie", 3));
        var seven = new PlayerProgress(Map.of(), Set.of(), Map.of("Zombie", 7, "Vampire", 5));
        var both = List.of("Revenant Horror V", "Revenant Horror IV");
        assertEquals("From Tier IV, may need a Slayer level", from(both, PlayerProgress.NONE));
        assertEquals("From Tier IV", from(both, seven));
        assertEquals("From Tier V, needs Zombie Slayer 7", from(List.of("Revenant Horror V"), three));
        assertEquals("From Tier V", from(List.of("Revenant Horror V"), seven));
        assertEquals("", from(List.of("Revenant Horror I", "Revenant Horror V"), three), "every tier has it");
        assertEquals("", from(List.of("Revenant Horror V", "Crypt Ghoul"), three), "another mob has it too");
        assertEquals("", from(List.of(), three));
        assertEquals("Needs Zombie Slayer 7", needs("Revenant Horror V", PlayerProgress.NONE));
        assertFalse(locked("Revenant Horror V", PlayerProgress.NONE), "nobody has seen the level");
        assertTrue(locked("Revenant Horror V", three));
        // The Rift opens every tier with Combat alone, and its line ends at 5.
        assertEquals("From Tier V, may need a Slayer level", from(List.of("Riftstalker Bloodfiend V"), three));
        assertEquals("From Tier V", from(List.of("Riftstalker Bloodfiend V"), seven));
        assertFalse(heldBack("Ghost", PlayerProgress.NONE));
    }

    @Test void whatAChanceMeansInKills() {
        assertEquals(69, tries(.01, .5));
        assertEquals(230, tries(.01, .9));
        assertEquals(1, tries(1, .9));
        assertEquals(1, tries(.5, .5));
        assertEquals(.366, none(.01, 100), .001);
        assertEquals("50% after 69 kills, 90% after 230", milestones(.01, "kills"));
        assertEquals("", milestones(.2, "kills"));
        assertEquals("", milestones(0, "kills"));
        assertEquals("250 kills · about 92% would have it by now", byNow(250, none(.01, 250)));
        assertEquals("2,000 kills · over 99% would have it by now", byNow(2000, none(.01, 2000)));
        assertEquals("", byNow(9, 0), "too few to say anything");
        assertEquals("", byNow(50, none(.00001, 50)));
    }

    @Test void wordsForTheChance() {
        assertEquals("About 1 in 39 with your 156 Magic Find", yours(.01, .01, 156));
        assertEquals("About 26% with your 156 Magic Find", yours(.1, .1, 156));
        assertEquals("About 2.6 times with your 156 Magic Find", yours(1, 1, 156));
        assertEquals("About 3 times with your 200 Magic Find", yours(1, 1, 200));
        assertEquals("About 1 in 200 to 400 with your 150 Magic Find", yours(.001, .002, 150));
        assertEquals("1 in 20 or better", range(.02, .08, 150));
        assertEquals("+25 Magic Find saves about 4 kills", more(.01, 150, 25));
        assertEquals("", more(.05, 400, 25), "less than a kill");
        assertEquals("", more(.001, 500, 25), "at the cap");
        assertEquals("One in about 2h 0m at your pace", time(.01, 50));
        assertEquals("One in about 25h at your pace", time(.001, 40));
        assertEquals("One in about 6m at your pace", time(.1, 100));
        assertEquals("", time(.01, 0));
    }

    @Test void whatDecidesADrop() {
        assertEquals(Luck.MAGIC_FIND, luck("Ghost", "Dwarven Mines", "SORROW"));
        assertEquals(Luck.MAGIC_FIND, luck("Revenant Horror II", "Hub", "REVENANT_CATALYST"));
        assertEquals(Luck.METER, luck("Revenant Horror V", "Hub", "SCYTHE_BLADE"));
        assertEquals(Luck.METER, luck("Revenant Horror V", "Hub", "SHARD_REVENANT"), "a slayer's shard is a plain drop");
        assertEquals(Luck.UNKNOWN, luck("Ghost", "Dwarven Mines", "SHARD_GHOST"));
        assertEquals(Luck.UNKNOWN, luck("Revenant Horror V", "Hub", "DYE_MATCHA"));
        assertEquals(Luck.UNKNOWN, luck("Superior Ender Dragon", "The End", "DRAGON_HORN"));
        assertEquals(Luck.UNKNOWN, luck("Bonzo", "The Catacombs", "BONZO_STAFF"));
        assertEquals(Luck.UNKNOWN, luck("Bacte", "The Rift", "X"));
        assertEquals(Luck.UNKNOWN, luck("Locust", "Garden", "X"));
        assertEquals(Luck.UNKNOWN, luck("Red Gift", "", "X"));
        assertEquals(Luck.UNKNOWN, luck("Lapis Corpse", "Glacite Mineshafts", "X"));
        assertEquals(Luck.IGNORED, luck("Ashfang", "Crimson Isle", "X"));
        assertEquals(Luck.IGNORED, luck("Atoned Champion", "Hub", "X"));
        assertEquals(Luck.IGNORED, luck("Special Zealot", "The End", "SUMMONING_EYE"));
        assertEquals("stridersurfer", counter("Stridersurfer (Sea Creature)"));
    }
}
