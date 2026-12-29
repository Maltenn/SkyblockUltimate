package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SalvageVerdict.Kind.KEEP;
import static io.github.maltenn.skyblockultimate.features.items.SalvageVerdict.Kind.SAFE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.features.items.SalvageVerdict.Rules;
import io.github.maltenn.skyblockultimate.features.items.SalvageVerdict.Verdict;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class SalvageVerdictTest {
    private static final Rules DEFAULTS = new Rules(50, 100_000, true, true);
    private static final OptionalDouble PRICE = OptionalDouble.of(20_000);
    private static final String SWORD = "RARE DUNGEON SWORD";

    private static SkyblockItem item(String json, String name, String lore) {
        return ItemReader.read(ItemReader.parseJson(json), name, List.of(lore), 1).orElseThrow();
    }

    private static SkyblockItem sword(String fields) {
        return item("{" + fields + "\"id\":\"BLADE\"}", "Blade", SWORD);
    }

    private static Optional<Verdict> judge(SkyblockItem item) {
        return SalvageVerdict.judge(item, PRICE, DEFAULTS);
    }

    @Test
    void requiresKnownStackValueStrictlyBelowLimitForGear() {
        var plain = sword("");
        assertEquals(Optional.of(new Verdict(SAFE, "~20k", PRICE)), judge(plain));
        for (var value : List.of(OptionalDouble.empty(), OptionalDouble.of(100_000), OptionalDouble.of(150_000))) {
            assertTrue(SalvageVerdict.judge(plain, value, DEFAULTS).isEmpty());
        }
    }

    @Test
    void neverCallsAnAccessoryOrToolSafe() {
        // Types recorded 2026-12-17: Treasure Artifact and Dungeonbreaker.
        for (String line : List.of("EPIC DUNGEON ACCESSORY", "SPECIAL DUNGEON PICKAXE")) {
            assertTrue(judge(item("{\"id\":\"THING\"}", "Thing", line)).isEmpty(), line);
            assertEquals(KEEP, judge(item("{\"id\":\"THING\",\"rarity_upgrades\":1}", "Thing", line))
                    .orElseThrow().kind(), line);
        }
    }

    @Test
    void protectsRollsEvenWithoutPriceAndPrioritizesRecombobulation() {
        var roll = sword("\"baseStatBoostPercentage\":50,\"is_shiny\":1,");
        assertEquals(new Verdict(KEEP, "quality 50/50", PRICE), judge(roll).orElseThrow());
        assertEquals("recombobulated", judge(sword("\"rarity_upgrades\":1,\"baseStatBoostPercentage\":50,"))
                .orElseThrow().reason());
        var low = sword("\"baseStatBoostPercentage\":30,");
        assertEquals(SAFE, judge(low).orElseThrow().kind());
        assertEquals(new Verdict(KEEP, "quality 30/50", OptionalDouble.empty()),
                SalvageVerdict.judge(low, OptionalDouble.empty(), new Rules(25, 0, true, true)).orElseThrow());
        assertEquals(KEEP, SalvageVerdict.judge(sword("\"baseStatBoostPercentage\":50,"), PRICE,
                new Rules(50, 100_000, false, false)).orElseThrow().kind());
    }

    @Test
    void shinyBeforeStarsBeforeUpgrades() {
        var stars = sword("\"upgrade_level\":3,");
        var shiny = sword("\"is_shiny\":1,");
        assertEquals(new Verdict(KEEP, "3 stars", PRICE), judge(stars).orElseThrow());
        assertEquals(new Verdict(KEEP, "shiny", PRICE), judge(shiny).orElseThrow());
        assertEquals("shiny", judge(sword("\"is_shiny\":1,\"upgrade_level\":3,\"baseStatBoostPercentage\":4,"))
                .orElseThrow().reason());
        for (var drop : List.of(shiny, stars)) {
            assertEquals(SAFE, SalvageVerdict.judge(drop, PRICE, new Rules(50, 100_000, false, false))
                    .orElseThrow().kind());
        }
        for (String fields : List.of("\"modifier\":\"sharp\",", "\"enchantments\":{\"sharpness\":1},")) {
            assertEquals(SAFE, judge(sword(fields)).orElseThrow().kind(), "drops come like this");
        }
        for (String fields : List.of("\"hot_potato_count\":1,", "\"enchantments\":{\"growth\":6},", "\"enchantments\":{\"ultimate_wise\":1},", "\"gems\":{\"JADE_0\":\"FINE\"},")) {
            assertEquals(new Verdict(KEEP, "upgraded", PRICE), judge(sword(fields)).orElseThrow());
        }
    }

    @Test
    void ignoresOtherDropsAndPets() {
        for (String lore : List.of("RARE DUNGEON ITEM", "RARE SWORD")) {
            assertTrue(judge(item("{\"id\":\"OTHER\"}", "Other", lore)).isEmpty());
        }
        assertTrue(judge(item("""
                {"id":"PET","petInfo":{"type":"BINGO","tier":"EPIC","exp":62}}
                """, "Bingo", SWORD)).isEmpty());
    }

    @Test
    void onlyListedJunkAndHealingEightSplashPotions() {
        var sell = Optional.of(new Verdict(SAFE, "sell", PRICE));
        for (String id : List.of("DEFUSE_KIT", "TRAINING_WEIGHTS", "DUNGEON_LORE_PAPER", "REVIVE_STONE")) {
            var junk = item("{\"id\":\"" + id + "\"}", id, "COMMON DUNGEON ITEM");
            assertEquals(sell, judge(junk));
            assertTrue(SalvageVerdict.judge(junk, OptionalDouble.empty(), DEFAULTS).isEmpty());
        }
        assertEquals(KEEP, judge(item("{\"id\":\"DEFUSE_KIT\",\"hot_potato_count\":1}", "Kit", ""))
                .orElseThrow().kind());
        String potion = "{\"id\":\"POTION\"}";
        for (String name : List.of("Healing VIII Splash Potion", "Strong Healing VIII Splash Potion ✦")) {
            assertEquals(sell, judge(item(potion, name, "")));
        }
        assertTrue(judge(item(potion, "Healing Splash Potion", "")).isEmpty());
        assertTrue(judge(item("{\"id\":\"OTHER\"}", "Healing VIII Splash Potion", "")).isEmpty());
    }
}
