package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.FishingPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class FishingPatternsTest {
    @Test
    void theGameWritesTwoArticlesBeforeSomeShards() {
        var match = FishingPatterns.CATCH.compiled().matcher("GOOD CATCH! You caught an a Shinyfish Shard!");
        assertTrue(match.matches());
        assertEquals("Shinyfish Shard", match.group("item"));
    }

    @Test
    void blazingVolcanoArea() {
        var catalog = new PatternCatalog();
        var area = TrophySpotSignals.VOLCANO;
        catalog.observed("SkyHanni DiscordLocationKey.kt, Skysoft SkyBlockLocationCatalog.kt", area);
        assertEquals(Confidence.OBSERVED, catalog.entries().iterator().next().confidence());
        for (String line : area.examples()) assertTrue(catalog.compiled(area).matcher(line).matches());
        for (String line : List.of("Volcano", "Blazing Volcano 2", "Magma Chamber"))
            assertFalse(catalog.compiled(area).matcher(line).matches());
    }

    private static Matcher match(TextPattern pattern, String text) {
        var matcher = pattern.compiled().matcher(text);
        assertTrue(matcher.matches(), text);
        pattern.anchor().ifPresent(anchor -> assertTrue(text.contains(anchor)));
        return matcher;
    }

    @TestFactory
    List<DynamicTest> oneTestPerKey() {
        var patterns = new ArrayList<>(List.of(FishingPatterns.CATCH, FishingTracker.TROPHY,
                SeaCreatureSpecies.DOUBLE_HOOK_ALT,
                SeaCreatureSpecies.DOUBLE_HOOK, BarnPatterns.CAP, BaitReadings.SELECTED, BaitReadings.REMAINING,
                BaitReadings.STORAGE, BaitReadings.STORED, BaitReadings.FESTIVAL, BaitReadings.EVENT_ENDS, BaitReadings.ROD,
                TrophyMenus.TITLE, TrophyMenus.TIER, TrophyMenus.RANK, TrophyMenus.CAUGHT, TrophyMenus.FILLET));
        patterns.addAll(SeaCreatureSpecies.PATTERNS.values());
        patterns.addAll(FishingTracker.COMMON_CATCHES);
        SeaCreatureAlerts.CREATURES.forEach(c -> patterns.add(c.pattern()));
        patterns.addAll(AreaPatterns.ALL);
        patterns.addAll(GoldenFishPatterns.ALL);
        patterns.addAll(TotemPatterns.ALL);
        patterns.addAll(LootsharePatterns.ALL);
        patterns.addAll(PartyCatchPatterns.ALL);
        patterns.add(SlugfishTimer.QUEST);
        patterns.addAll(TreasurePatterns.ALL);
        patterns.addAll(RecordPatterns.ALL);
        patterns.addAll(ReadyPatterns.ALL);
        patterns.addAll(SpeedPatterns.ALL);
        patterns.addAll(BottlePatterns.ALL);
        patterns.addAll(RodPartPatterns.ALL);
        patterns.addAll(JunkBookPatterns.ALL);
        patterns.addAll(HotspotPatterns.ALL);
        patterns.add(TrophySpotSignals.VOLCANO);
        return patterns.stream().map(p -> DynamicTest.dynamicTest(p.key().value(), () -> {
            for (String line : p.examples()) match(p, line);
        })).toList();
    }

    @Test
    void rewardsKeepNamesSeparateFromAmountsAndLevels() {
        var loot = FishingPatterns.CATCH;
        loot.examples().forEach(line -> match(loot, line));
        for (String amount : List.of("36,064", "133,431")) {
            var coins = match(loot, "\uE025 GREAT CATCH! You caught " + amount + " Coins!");
            assertEquals(amount, coins.group("count"));
            assertEquals("Coins", coins.group("item"));
        }
        for (String grade : List.of("GOOD", "GREAT", "OUTSTANDING")) {
            assertEquals("Squid", match(loot, "\uE025 " + grade + " CATCH! You caught a [Lvl 1] Squid!").group("item"));
        }
        assertEquals("Fish Bait", match(loot, "GOOD CATCH! You found a Fish Bait.").group("item"));
        var shard = match(loot, "\uE025 GOOD CATCH! You caught Water Snake Shard x3!");
        assertEquals("3", shard.group("suffix"));
        assertEquals("Water Snake Shard", shard.group("item"));
        assertFalse(loot.compiled().matcher("Party > Bob: GOOD CATCH! You found a Fish Bait.").matches());
    }

    @Test
    void trophyCatchesAndDisplayAliasesShareKeys() {
        var trophy = FishingTracker.TROPHY;
        for (String name : List.of("Blobfish", "Lavahorse", "Lava Horse", "Obfuscated-1", "Obfuscated-2",
                "Obfuscated-3", "Steaming Hot Flounder", "Steaming-Hot Flounder")) {
            var result = match(trophy, "\uE02A TROPHY FISH! You caught " + name + " SILVER!");
            assertEquals(name, result.group("fish"));
            assertEquals("SILVER", result.group("tier"));
            assertTrue(TrophyCatalog.byName(name).isPresent());
        }
        assertFalse(trophy.compiled().matcher("NEW DISCOVERY: Blobfish DIAMOND").matches());
        // Feesh TrophyCatchPublisher.kt: a double catch ends in " x2".
        var twice = match(trophy, "\uE02A TROPHY FISH! You caught Mana Ray BRONZE x2!");
        assertEquals("Mana Ray", twice.group("fish"));
        assertEquals("BRONZE", twice.group("tier"));
        assertEquals("2", twice.group("count"));
        assertNull(match(trophy, "\uE02A TROPHY FISH! You caught a Lavahorse BRONZE!").group("count"));
    }

    @Test
    void seaCreatureLinesFromFeeshAndSkyHanniRepo() {
        for (String line : List.of("Pitch darkness reveals a Night Squid.",
                "A massive Titanoboa surfaces. Its body stretches as far as the eye can see.",
                "You've discovered a Hub Guardian of the sea.",
                "You have awoken the Outpost Protector, prepare for a battle!",
                "A majestic creature rises from the water. It's a Manta Ray.")) {
            assertFalse(SeaCreatureCatalog.catchName(line).isEmpty(), line);
            assertTrue(SeaCreatureSpecies.PATTERNS.values().stream()
                    .anyMatch(p -> p.compiled().matcher(line).matches()), line);
        }
    }

    @Test
    void selectedBait() {
        assertEquals("Fish Bait", match(BaitReadings.SELECTED, "Active Bait: Fish Bait").group("name"));
        assertEquals("No Bait", match(BaitReadings.SELECTED, "Bait: No Bait").group("name"));
    }

    @Test
    void remainingAndObfuscatedBaits() {
        assertEquals(49, BaitReadings.number(BaitReadings.REMAINING, List.of("Bait Remaining: 49")));
        for (var tier : TrophyTier.values()) {
            assertTrue(BaitReadings.bait("OBFUSCATED_FISH_1_" + tier));
            assertTrue(BaitReadings.bait("OBFUSCATED_FISH_2_" + tier));
            assertFalse(BaitReadings.bait("OBFUSCATED_FISH_3_" + tier));
        }
    }

    @Test
    void storageTitles() {
        assertNotNull(match(BaitReadings.STORAGE, "Fishing Bag").group("bag"));
        assertNull(match(BaitReadings.STORAGE, "Fishing Sack").group("bag"));
        assertNull(match(BaitReadings.STORAGE, "Enchanted Agronomy Sack").group("bag"));
    }

    @Test
    void storedAmountIgnoresCapacity() {
        var pattern = BaitReadings.STORED;
        assertEquals(28183, BaitReadings.number(pattern, List.of("Stored: 28,183/60.5k")));
        assertEquals(0, BaitReadings.number(pattern, List.of("Stored: 0/60.5k")));
        assertEquals(1200, BaitReadings.number(pattern, List.of("1.2K/60.5k")));
        assertEquals(2500000, BaitReadings.number(pattern, List.of("III: 2.5m/3M")));
        assertEquals(1500000000, BaitReadings.number(pattern, List.of("Stored: 1.5B/3b")));
        assertEquals(-1, BaitReadings.number(pattern, List.of("Stored: 9999999999999B")));
    }

    @Test
    void festival() {
        match(BaitReadings.FESTIVAL, "Event: Fishing Festival 12m");
        assertFalse(BaitReadings.FESTIVAL.compiled().matcher("Fishing Festivals").matches());
    }

    @Test
    void rodType() {
        match(BaitReadings.ROD, "LEGENDARY FISHING ROD");
        match(BaitReadings.ROD, "FISHING WEAPON");
        assertFalse(BaitReadings.ROD.compiled().matcher("FISHING BAIT").matches());
    }

    @Test
    void areaDropKeepsItemSeparateFromMagicFind() {
        for (String line : AreaPatterns.DROP.examples()) {
            var item = match(AreaPatterns.DROP, line).group("item");
            assertFalse(item.contains("+"), line);
        }
        var drop = match(AreaPatterns.DROP, "INSANE DROP!  (1,200x Thunder Shard) (+183\uE01A Magic Find)");
        assertEquals("1,200", drop.group("count"));
        assertEquals("Thunder Shard", drop.group("item"));
    }

    @Test
    void lootShareAllowsNamedAssistanceWithoutPunctuation() {
        var result = match(LootsharePatterns.SHARE, "LOOT SHARE You received a Thunder Fragment for assisting Finch");
        assertEquals("Finch", result.group("player"));
        assertFalse(LootsharePatterns.SHARE.compiled().matcher(
                "LOOT SHARE! You received an Areita Shard from VirulentNyx catching an Areita!").matches());
    }

    @Test
    void rankedOwnerAndRemainingTime() {
        assertEquals("hannibal2", match(TotemPatterns.OWNER, "Owner: [MVP+] hannibal2").group("owner"));
        assertEquals(150, TotemScan.seconds(match(TotemPatterns.REMAINING, "Remaining: 2m 30s")).orElseThrow());
        assertEquals(5, TotemScan.seconds(match(TotemPatterns.REMAINING, "Remaining: 5s")).orElseThrow());
    }
}
