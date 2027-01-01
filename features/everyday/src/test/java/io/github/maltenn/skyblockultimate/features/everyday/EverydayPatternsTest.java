package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.CollectionMenuPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.AuctionPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.LevelTasksPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class EverydayPatternsTest {
    private static Menu menu(String type, MenuItem... items) {
        return new Menu(type, type, Optional.empty(), 54, List.of(items));
    }

    private static MenuItem stack(int slot, String name, String... lore) {
        return new MenuItem(slot, "minecraft:paper", Optional.empty(), 1, name, List.of(lore));
    }

    @Test
    void readsAmountsWithoutEatingSuffixesOrDependingOnBreakdownName() {
        var bits = BitsPatterns.read(menu("booster_cookie",
                stack(1, "Bits", "Bits Available: 19,176 (available)", "Bits Purse: 283.149"),
                stack(2, "Community Shop", "Fame Rank: Attaché")));
        assertEquals(19176L, bits.available());
        assertEquals(283149L, bits.purse());
        assertEquals("Attaché", bits.rank());
        var mp = MagicalPowerPatterns.read(menu("thaumaturgy", stack(48, "Details", "Total: 1.263 Accessory Power")));
        assertEquals(1263L, mp.mp());
    }

    @Test
    void activeWithoutTimeCannotCancelAnExistingTimer() {
        var clock = new TowerClock();
        clock.activeUntil = 5000;
        clock.read(TowerPatterns.read(menu("chocolate_factory", stack(1, "Time Tower I", "Status: ACTIVE"))), 1000);
        assertEquals(5000, clock.activeUntil);
    }

    @Test
    void magicFindIsSeparateFromItemEvenWithoutPercent() {
        for (var suffix : List.of(" ✯", "% ✯", "% \uE01A")) {
            var match = ChatAlerts.RARE_DROP.compiled().matcher("RARE DROP! Enchanted Book (+208" + suffix + " Magic Find)");
            assertTrue(match.matches());
            assertEquals("Enchanted Book", match.group("item"));
            assertEquals("208", match.group("mf"));
        }
    }

    @TestFactory
    List<DynamicTest> everyKeyMatchesItsExamplesAndDispatchAnchor() throws IllegalAccessException {
        var tests = new ArrayList<DynamicTest>();
        var keys = new HashSet<String>();
        for (var owner : List.of(
                NavPatterns.class, AuctionPatterns.class, AutopetPatterns.class, SackPatterns.class, AuctionBid.class, BeaconPatterns.class, BitsPatterns.class,
                BridgePatterns.class, CalcSigns.class, ChatAlerts.class, PetLinePatterns.class, ChatChannelPatterns.class, PartyPatterns.class, ProfileIconPatterns.class,
                ChatFormatPatterns.class, CompactPatterns.class, EffectPatterns.class, ElectionReadings.class,
                io.github.maltenn.skyblockultimate.api.item.AbilityLore.class, io.github.maltenn.skyblockultimate.api.item.AbilityTimers.class,
                ExtraStatPatterns.class, FilterPatterns.class, GriffinPatterns.class, JerryPatterns.class, SpookyPatterns.class,
                FrozenTreasurePatterns.class, GiftPatterns.class, BeachBallPatterns.class,
                DicePatterns.class, DyeMenus.class, BankPatterns.class, BuyPatterns.class,
                io.github.maltenn.skyblockultimate.api.skyblock.FruitBowlPatterns.class,
                io.github.maltenn.skyblockultimate.api.skyblock.StewPatterns.class,
                WinterPatterns.class, SeasonLockedPatterns.class, CollectionMenuPatterns.class, LevelTasksPatterns.class,
                LevelBarPatterns.class, MagicalPowerPatterns.class, PromptPatterns.class,
                QuiverPatterns.class, TowerPatterns.class, WeatherPatterns.class,
                StreamerPatterns.class, XpPatterns.class)) {
            for (var field : owner.getDeclaredFields()) {
                if (field.getType() != TextPattern.class) continue;
                field.setAccessible(true);
                var pattern = (TextPattern) field.get(null);
                String key = pattern.key().value();
                assertTrue(keys.add(key), key);
                tests.add(DynamicTest.dynamicTest(key, () -> {
                    for (String line : pattern.examples()) {
                        assertTrue(line.contains(pattern.anchor().orElse("")), line);
                        assertTrue(pattern.compiled().matcher(line).matches(), line);
                    }
                }));
            }
        }
        return tests;
    }

    @Test
    void partialPagePreservesOtherEffectsAndReadsHours() {
        var item = new MenuItem(1, "minecraft:potion", Optional.empty(), 1,
                "§aGod Potion", List.of("Remaining: 105:01:34"));
        var page = new Menu("effects", "(1/2) Active Effects", Optional.of("1/2"), 54, List.of(item));
        var reading = EffectPatterns.read(page);
        assertFalse(reading.full());
        assertEquals(Map.of("God Potion", 378094L), reading.times());
        assertEquals(Map.of("Pest Repellent MAX", 12L, "Pest Repellent", 3480L, "Mushed Glowy Tonic", 2580L),
                EffectPatterns.readTab(List.of(" Repellent: MAX (12s)", " Repellent: Regular (58m)",
                        "     Mushed Glowy Tonic I 43m")).times());
    }

    @Test
    void splashExtractsEffectAndSkipsPlayer() {
        var match = EffectPatterns.GAINED.compiled().matcher(
                "BUFF! You were splashed by Alex with Poisoned Candy I! Press TAB or type /effects to view your active effects!");
        assertTrue(match.matches());
        assertEquals("Poisoned Candy I", match.group("name"));
        assertNull(match.group("time"));
    }

    @Test
    void rejectsStashAndOwnDeaths() {
        assertFalse(ChatChannelPatterns.DM.compiled().matcher("From stash: 12 apples").matches());
        for (String death : List.of("died", "died to a trap", "died to a mob")) {
            assertFalse(FilterPatterns.DEATHS.compiled().matcher(" ☠ You " + death + " and became a ghost.").matches());
        }
    }

    @Test
    void readsTowerDurationAndFreeForgeCount() {
        TowerClock clock = new TowerClock();
        clock.charges = 3;
        clock.activated(100, 2);
        assertEquals(100 + 2 * TowerClock.HOUR, clock.activeUntil);
        var forge = QuiverPatterns.FORGE.compiled().matcher("Jax forged Flint Arrow x386!");
        assertTrue(forge.matches());
        assertEquals("386", forge.group("count"));
        assertEquals("Flint Arrow", forge.group("type"));
    }

    @Test
    void dropGroups() {
        captures("VERY RARE DROP! (2x Foul Flesh)", "item", "Foul Flesh", "count", "2");
        captures("RARE DROP! Mutant Nether Wart x9 (+134)", "item", "Mutant Nether Wart", "xcount", "9",
                "bonus", "134", "mf", null);
        captures("PET DROP! Slug (+1300☘)", "bonus", "1300", "mf", null);
        captures("RARE DROP! Sorrow (+183 Magic Find)", "mf", "183");
        captures("RARE DROP! You dropped 48x Enchanted Melon Slice!", "ditem", "Enchanted Melon Slice", "dcount", "48");
        captures("RARE DROP! You dug out a Griffin Feather!", "ditem", "Griffin Feather");
        captures("CRAZY RARE DROP! [Brimstone Handle]", "item", "Brimstone Handle");
        captures("RARE DROP! Not Just a Pest Vinyl (Cocoaleech)", "item", "Not Just a Pest Vinyl (Cocoaleech)");
        captures("RARE DROP! Enchanted Book (+208%  Magic Find)", "item", "Enchanted Book", "mf", "208");
        for (String line : List.of("Party > Name: RARE DROP! lol", "RARE DROP! Player: Foul Flesh",
                "UNCOMMON DROP! You dropped 24x Enchanted Melon Slice!",
                "FLOOR DROP! You found Litterbug Shard on the ground!", "RARE CROP! Wheat (+12.5)")) {
            assertFalse(ChatAlerts.RARE_DROP.compiled().matcher(line).matches(), line);
        }
    }

    private static void captures(String line, String... groups) {
        var matcher = ChatAlerts.RARE_DROP.compiled().matcher(line);
        assertTrue(matcher.matches(), line);
        for (int i = 0; i < groups.length; i += 2) assertEquals(groups[i + 1], matcher.group(groups[i]));
    }
}
