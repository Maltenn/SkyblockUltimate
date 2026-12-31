package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.CookieBuff;
import io.github.maltenn.skyblockultimate.api.item.EssencePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.BazaarPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class ItemPatternAuditTest {
    @TestFactory
    Stream<DynamicTest> examplesByKey() throws IllegalAccessException {
        var patterns = new ArrayList<>(EssencePatterns.ALL);
        patterns.addAll(FannPatterns.ALL);
        patterns.addAll(List.of(SackPatterns.SUMMARY, SackPatterns.HEADER, SackPatterns.ROW, SackPatterns.MORE));
        for (Class<?> holder : List.of(
                ItemDetailPatterns.class, DamageStats.class, StatReading.class,
                AccessoryPatterns.class, AnvilPatterns.class, AuctionComparePatterns.class, BazaarMenus.class, BulkSalePatterns.class, CompactorPatterns.class, ConsumeHints.class, CraftPlanPatterns.class,
                EnchantBlock.class, EquipmentPatterns.class, FamePatterns.class, FillPatterns.class, BazaarPatterns.class, GeorgePatterns.class,
                FactoryPatterns.class,
                ChocolatePatterns.class, RabbitPatterns.class, ItemPatterns.class, CookieBuff.class, LoadoutPatterns.class, MenuFocusPatterns.class, MinionPatterns.class,
                MinionStorageReading.class, NpcShopPatterns.class, OrderPatterns.class, PetItemPatterns.class, PetLevelingPatterns.class, SackContentPatterns.class,
                SalvagePatterns.class, SearchPatterns.class, SlotLabelPatterns.class, StoragePatterns.class,
                ExperimentPatterns.class, SupercraftPatterns.class, SuperpairsPatterns.class, TradePatterns.class, TuningPatterns.class, PowerStonePatterns.class, ReforgePatterns.class, WikiTitles.class)) {
            for (var field : holder.getDeclaredFields()) {
                if (field.getType() == TextPattern.class) patterns.add((TextPattern) field.get(null));
            }
        }
        var keys = new HashSet<>();
        return patterns.stream().map(pattern -> DynamicTest.dynamicTest(pattern.key().value(), () -> {
            assertTrue(keys.add(pattern.key()));
            for (var example : pattern.examples()) {
                var plain = example.replaceAll("§.", "");
                assertTrue(pattern.compiled().matcher(plain).matches(), example);
                pattern.anchor().ifPresent(anchor -> assertTrue(plain.contains(anchor)));
            }
        }));
    }

    @Test
    void bazaarAmountsAndProducts() {
        var claim = OrderPatterns.BUY_CLAIM.compiled().matcher(
                "[Bazaar] Claimed 24x Nessie Shard worth 4.8M coins bought for 202k each!");
        assertTrue(claim.matches());
        assertEquals("Nessie Shard", claim.group("item"));
        assertEquals(202000, OrderPatterns.number(claim.group("price")));
        assertEquals(4800000, OrderPatterns.number(claim.group("coins")));
        assertEquals(1500000000, OrderPatterns.number("1.5B"));
        var refund = OrderPatterns.SELL_CANCEL.compiled().matcher(
                "[Bazaar] Cancelled! Refunded 12x Wheat from cancelling sell offer!");
        assertTrue(refund.matches());
        assertEquals("Wheat", refund.group("item"));
        var flip = OrderPatterns.FLIP.compiled().matcher(
                "[Bazaar] Order Flipped! 5x Coal for 13.0 coins of total expected profit.");
        assertTrue(flip.matches());
        assertEquals("13.0", flip.group("profit"));
    }

    @Test
    void abbreviatedSacksAndFilteredGems() {
        var menu = new Menu("sack", "Gemstones Sack", Optional.empty(), 54, List.of(
                new MenuItem(1, "gem", Optional.empty(), 1, " Rough Jade Gemstone", List.of(" Amount: 5,968")),
                new MenuItem(2, "ore", Optional.empty(), 1, "Ore", List.of("Stored: 60.5k/60.5k")),
                new MenuItem(3, "ore", Optional.empty(), 1, "Other", List.of("Stored: 1.2M/3b"))));
        var lines = SackReading.read(menu, n -> Optional.empty()).orElseThrow().lines();
        assertEquals("ROUGH_JADE_GEM", lines.getFirst().key());
        assertEquals(5968, lines.getFirst().amount());
        assertEquals(60480, lines.get(1).amount());
        assertEquals(1200000, lines.getLast().amount());
        assertEquals(3000000000L, lines.getLast().capacity().orElseThrow());
    }

    @Test
    void monthsAreNotMinutes() {
        assertEquals(319 * 86400L, CookieBuff.time("", List.of("10 months, 19 days")).orElseThrow());
        assertEquals(140 * 86400L + 8 * 3600 + 35 * 60 + 36,
                CookieBuff.time("140d 8h 35m 36s", List.of()).orElseThrow());
    }

    @Test
    void skinMarkersAndQuotedSearch() {
        var pet = WikiTitles.PET.compiled().matcher("[Lvl 100] Griffin ✦");
        assertTrue(pet.matches());
        assertEquals("Griffin", pet.group("pet"));
        assertTrue(pet.reset("[Lvl 200] [122✦] Golden Dragon").matches());
        assertEquals("Golden Dragon", pet.group("pet"));
        var title = AuctionComparePatterns.SEARCH_TITLE.compiled().matcher("Auctions: \"\"sugoma\"\"");
        assertTrue(title.matches());
        assertEquals("\"sugoma\"", title.group("term"));
    }

    @Test
    void menuVariants() {
        var catalog = new PatternCatalog();
        MenuTypes.register(catalog);
        assertEquals("loadouts", MenuTypes.recognise(catalog, "(1/3) Loadout").orElseThrow().type());
        assertEquals("minion", MenuTypes.recognise(catalog, "Inferno Minion 1").orElseThrow().type());
        assertEquals(1, MinionPatterns.tier("1"));
        for (String bad : List.of("Inferno Minion Recipes", "Inferno Minion -> Capsaicin Eyed")) {
            assertTrue(MenuTypes.recognise(catalog, bad).isEmpty());
        }
    }
}
