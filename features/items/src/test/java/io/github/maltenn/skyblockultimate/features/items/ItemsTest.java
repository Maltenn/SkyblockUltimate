package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.CookieBuff;
import io.github.maltenn.skyblockultimate.api.item.ItemBar;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.ItemLocks;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The items module through the real wiring: tooltips and slot overlays as the game asks for them. */
class ItemsTest {
    @TempDir
    Path folder;

    private ReplayHarness harness;

    @BeforeEach
    void start() {
        List<ModuleDescriptor> modules = new GeneratedModule().modules();
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> Instant.parse("2026-12-14T12:00:00Z"),
                modules.toArray(ModuleDescriptor[]::new));
        harness.prices().bazaar("ENCHANTED_DIAMOND", 170.5, 160)
                .bazaar("ENCHANTMENT_ULTIMATE_WISE_5", 2_100_000, 1_900_000)
                .lowestBin("HYPERION", 950_000_000)
                .averageBin("HYPERION", 940_000_000, 925_000_000)
                .lowestBin("ENDER_DRAGON;4", 600_000_000)
                .npc("ENCHANTED_DIAMOND", 128)
                .npc("GOD_POTION_2", 0.5);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    private static SkyblockItem item(String json, String name, int count, String... lore) {
        return ItemReader.read(ItemReader.parseJson(json), name, List.of(lore), count).orElseThrow();
    }

    private List<String> tooltip(SkyblockItem item) {
        return harness.services().tooltips().lines(item).stream().map(TooltipLine::text).toList();
    }

    private static SkyblockItem pet(String type, String tier, double exp) {
        return item("""
                {"id":"PET","petInfo":{"type":"%s","tier":"%s","exp":%s}}
                """.formatted(type, tier, exp), "[Lvl 99] Unrelated Name", 1, "LEGENDARY PET");
    }

    @Test
    void petProgressUsesStoredDataAndRespondsToShift() {
        SkyblockItem pet = pet("RABBIT", "COMMON", 62);
        var registry = harness.services().tooltips();
        var expected = List.of(new TooltipLine("Level 1 → 2  62%  62/100 XP", TooltipLine.AQUA).asDetail(),
                new TooltipLine("To max: 5.6M XP", TooltipLine.GRAY));
        var cost = new TooltipLine("Craft cost 4k", TooltipLine.AQUA, true);
        var withCost = new java.util.ArrayList<>(expected);
        withCost.addFirst(cost);
        assertEquals(withCost, registry.lines(pet));
        assertEquals(expected, registry.lines(pet("BINGO", "EPIC", 62)));
        Settings settings = harness.kernel().services().get(Settings.class);
        settings.set(PetXp.SHIFT_ONLY, true);
        assertEquals(List.of(cost), registry.lines(pet));
        var expanded = new java.util.ArrayList<>(withCost);
        expanded.add(1, new TooltipLine("256× Rabbit · NPC shop", TooltipLine.GRAY, true));
        expanded.add(2, new TooltipLine("Enchanted Egg · craft", TooltipLine.GRAY, true));
        assertEquals(expanded, registry.lines(pet, true));
        settings.reset(PetXp.SHIFT_ONLY);
        assertEquals(withCost, registry.lines(pet));
        assertEquals(List.of("Craft cost 4k"), tooltip(pet("RABBIT", "COMMON", -1)));
    }

    @Test
    void dragonMilestonesAndOverflow() {
        assertEquals("To 100: 25.4M · To 200: 210.3M XP", tooltip(pet("GOLDEN_DRAGON", "LEGENDARY", 0)).getLast());
        var hatched = tooltip(pet("GOLDEN_DRAGON", "LEGENDARY", 25_353_230));
        assertEquals("Level 101 → 102  0%  0/5.6k XP", hatched.getFirst());
        assertEquals("To 200: 184.9M XP", hatched.getLast());
        assertEquals(List.of("Max level 200"), tooltip(pet("ROSE_DRAGON", "LEGENDARY", 210_255_385)));
        SkyblockItem maxed = pet("RABBIT", "COMMON", 9_024_785);
        assertEquals(List.of("Craft cost 4k", "Max +3.4M XP", "Level 108 without the limit"), tooltip(maxed));
        // A Golden Dragon goes on at 1,886,700 XP a level, and one XP short is not the next level.
        assertEquals(List.of("Max +1.9M XP"), tooltip(pet("ROSE_DRAGON", "LEGENDARY", 210_255_385 + 1_886_699)));
        assertEquals("Level 201 without the limit", tooltip(pet("ROSE_DRAGON", "LEGENDARY", 210_255_385 + 1_886_700)).getLast());
        harness.kernel().services().get(Settings.class).set(PetXp.SHOW_OVERFLOW, false);
        assertEquals(List.of("Craft cost 4k", "Max level 100"), tooltip(maxed));
    }

    @Test
    void onlyMatchingActivePetGetsRateAndTimeToNext() {
        var values = harness.session().values();
        values.publish(ValueKey.of("pet.xp_per_hour", Long.class)).set(3600L);
        values.publish(ValueKey.of("pet.name", String.class)).set("Blue Whale");
        values.publish(ValueKey.of("pet.level", Long.class)).set(1L);
        values.publish(ValueKey.of("pet.rarity", String.class)).set("COMMON");
        assertEquals("Next level: 38s · 3.6k XP/h", tooltip(pet("BLUE_WHALE", "COMMON", 62)).get(2));
        // Another pet, another rarity, another level: the game's bar already says what is left.
        for (var other : List.of(pet("RABBIT", "COMMON", 62), pet("BLUE_WHALE", "UNCOMMON", 62), pet("BLUE_WHALE", "COMMON", 100))) {
            assertTrue(tooltip(other).stream().noneMatch(line -> line.startsWith("Next level")), tooltip(other).toString());
        }
    }

    private Optional<String> slotText(SkyblockItem item) {
        return harness.services().slotOverlays().decoration(item, Optional.empty()).flatMap(SlotDecoration::text);
    }

    @Test
    void heldFuelAndWarningsFollowTheToolAcrossSwitches() {
        var values = harness.session().values();
        var held = values.publish(SkyblockValues.HELD_ITEM);
        var overlays = harness.services().slotOverlays();
        List<Map<String, Object>> events = new ArrayList<>();
        harness.kernel().services().get(Triggers.class).listen(FuelBar.LOW, events::add);
        SkyblockItem low = item("{\"id\":\"DRILL\",\"drill_fuel\":90}", "Drill", 1, "Fuel: 950/1k");
        held.set(low);
        assertEquals(90L, values.get(FuelBar.HELD).orElseThrow());
        assertEquals(9.0, values.get(FuelBar.PERCENT).orElseThrow());
        assertEquals(0.09f, overlays.bar(low).orElseThrow().fill());
        assertEquals(Optional.of("9%"), slotText(low));
        assertEquals(List.of(Map.of("item", "DRILL", "remaining", 90L, "percent", 9.0)), events);
        assertTrue(harness.alerts().contains("sound PING"));
        assertTrue(harness.alerts().contains("title Drill fuel low (90 left)"));
        held.clear();
        assertTrue(values.get(FuelBar.HELD).isEmpty());
        assertTrue(values.get(FuelBar.PERCENT).isEmpty());
        SkyblockItem pick = item("{\"id\":\"PICKONIMBUS\",\"pickonimbus_durability\":2000}", "Pick", 1);
        held.set(pick);
        held.set(low);
        held.set(item("{\"id\":\"DRILL\"}", "Drill", 1, "Fuel: 100/1000"));
        held.set(low);
        assertEquals(1, events.size());
        held.set(item("{\"id\":\"DRILL\"}", "Drill", 1, "Fuel: 101/1000"));
        held.set(low);
        assertEquals(2, events.size());
        held.set(item("{\"id\":\"DRILL\",\"drill_fuel\":123}", "Drill", 1));
        assertEquals(123L, values.get(FuelBar.HELD).orElseThrow());
        assertTrue(values.get(FuelBar.PERCENT).isEmpty());
        Settings settings = harness.kernel().services().get(Settings.class);
        settings.set(FuelBar.DRILLS, false);
        assertTrue(values.get(FuelBar.HELD).isEmpty());
        harness.ticks(20);
        assertTrue(overlays.bar(low).isEmpty());
        assertEquals(new ItemBar(1, 0x00FF00), overlays.bar(pick).orElseThrow());
        settings.set(FuelBar.PICKONIMBUS, false);
        held.set(pick);
        assertTrue(values.get(FuelBar.HELD).isEmpty());
    }

    @Test
    void priceLinesForAStack() {
        List<String> lines = tooltip(item("{\"id\":\"ENCHANTED_DIAMOND\"}", "Enchanted Diamond", 64,
                "RARE"));
        assertEquals(List.of("Bazaar (×64): Buy 10.9k (170.5 each) / Sell 10.2k (160 each)",
                "NPC sell: 8.2k (128 each)"), lines);
    }

    @Test
    void lowestBinForAPetAndABook() {
        assertTrue(tooltip(item("{\"id\":\"PET\",\"petInfo\":\"{\\\"type\\\":\\\"ENDER_DRAGON\\\",\\\"tier\\\":\\\"LEGENDARY\\\"}\"}",
                "[Lvl 100] Ender Dragon", 1)).contains("Lowest BIN: 600M"));
        assertTrue(tooltip(item("{\"id\":\"ENCHANTED_BOOK\",\"enchantments\":{\"ultimate_wise\":5}}", "Enchanted Book", 1))
                .contains("Bazaar: Buy 2.1M / Sell 1.9M"));
    }

    @Test
    void lowestBinShowsItsDayAndThreeDayMedians() {
        assertTrue(tooltip(item("{\"id\":\"HYPERION\"}", "Hyperion", 1, "LEGENDARY DUNGEON SWORD"))
                .contains("Lowest BIN: 950M · usual 1d 940M · 3d 925M"));
    }

    @Test
    void settingsSwitchLinesOff() {
        Settings settings = harness.kernel().services().get(Settings.class);
        settings.set(PriceTooltips.NPC, false);
        settings.set(PriceTooltips.STACK, false);
        assertEquals(List.of("Bazaar: Buy 170.5 / Sell 160"),
                tooltip(item("{\"id\":\"ENCHANTED_DIAMOND\"}", "Enchanted Diamond", 64, "RARE")));
    }

    @Test
    void upgradeAudit() {
        SkyblockItem bare = item("{\"id\":\"LIVID_DAGGER\",\"dungeon_item_level\":2,\"hot_potato_count\":10}",
                "Livid Dagger", 1, "This item can be reforged!", "LEGENDARY DUNGEON SWORD");
        assertTrue(tooltip(bare).stream().noneMatch(line -> line.startsWith("Missing")), "waits for Shift");
        List<String> audit = audit(bare);
        assertTrue(audit.getFirst().startsWith("Missing upgrades"), audit.toString());
        assertTrue(audit.get(1).startsWith("  From the table: "), audit.toString());
        Settings settings = harness.kernel().services().get(Settings.class);
        settings.set(UpgradeAudit.ENCHANTS, false);
        audit = audit(bare);
        assertTrue(audit.containsAll(List.of("  Recombobulator · +3.2% damage · no price", "  Reforge · 500 a roll",
                "  5 Fuming Potato Books · +3.7% damage · no price", "  The Art of War · +0.5% damage · no price", "  3 stars · no price")), audit.toString());
        assertTrue(audit.stream().noneMatch(line -> line.contains("From the table")), audit.toString());
        harness.prices().bazaar("RECOMBOBULATOR_3000", 7e6, 6e6);
        harness.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        harness.ticks(1);
        assertTrue(audit(bare).contains("  Recombobulator · +3.2% damage · 7M"), audit(bare).toString());
        SkyblockItem done = item("{\"id\":\"HYPERION\",\"modifier\":\"heroic\",\"rarity_upgrades\":1,\"upgrade_level\":5,"
                + "\"hot_potato_count\":15,\"art_of_war_count\":1}", "Heroic Hyperion", 1, "a MYTHIC DUNGEON SWORD a");
        assertEquals(List.of(), audit(done));
        SkyblockItem block = item("{\"id\":\"ENCHANTED_DIAMOND\"}", "Enchanted Diamond", 1, "RARE");
        assertEquals(List.of(), audit(block));
    }

    private List<String> audit(SkyblockItem item) {
        return harness.services().tooltips().ownedLines(item, true).stream()
                .filter(owned -> owned.owner().toString().equals("items.upgrade_audit"))
                .map(owned -> owned.line().text()).toList();
    }

    @Test
    void slotText() {
        assertEquals(Optional.of("99"), slotText(item(
                "{\"id\":\"PET\",\"petInfo\":\"{\\\"type\\\":\\\"ENDER_DRAGON\\\",\\\"tier\\\":\\\"LEGENDARY\\\"}\"}",
                "[Lvl 99] Ender Dragon", 1)));
        assertEquals(Optional.of("2"), slotText(item("{\"id\":\"HYPERION\",\"upgrade_level\":7}", "Hyperion", 1)));
        assertEquals(Optional.of("V"), slotText(item("{\"id\":\"ENCHANTED_BOOK\",\"enchantments\":{\"ultimate_wise\":5}}",
                "Enchanted Book", 1)));
        assertEquals(Optional.of("XI"), slotText(item("{\"id\":\"COBBLESTONE_GENERATOR_11\"}", "Cobblestone Minion XI", 1)));
        assertEquals(Optional.of("268"), slotText(item("{\"id\":\"NEW_YEAR_CAKE\",\"new_years_cake\":268}", "New Year Cake", 1)));
        assertTrue(slotText(item("{\"id\":\"ENCHANTED_DIAMOND\"}", "Enchanted Diamond", 1)).isEmpty());
    }

    @Test
    void cookieBuffTime() {
        assertEquals(3L * 86_400 + 4 * 3_600 + 12 * 60, CookieBuff.time("", List.of("3d 4h 12m")).getAsLong());
        assertEquals(2 * 3_600 + 5 * 60, CookieBuff.time("2h 5m", List.of()).getAsLong());
        assertEquals(0, CookieBuff.time("", List.of("Not active! Obtain booster cookies")).getAsLong());
        assertTrue(CookieBuff.time("", List.of("something else")).isEmpty());
        // Tab footer, live recording 2026-12-14-menus.jsonl.gz and SkyHanni TabListReader (inactive).
        assertEquals(12L * 86_400 + 10 * 3_600, CookieBuff.footer(List.of("", "Active Effects",
                "Celestial Mason Jar I 8h", "", "Cookie Buff", "12 days, 10 hours", "", "Upgrades")).getAsLong());
        assertEquals(0, CookieBuff.footer(List.of("Cookie Buff",
                "Not active! Obtain booster cookies from the community", "shop in the hub.")).getAsLong());
        assertTrue(CookieBuff.footer(List.of("Active Effects", "No effects active.")).isEmpty());
        assertEquals("3d 4h", FactoryCards.shortTime(3L * 86_400 + 4 * 3_600 + 59));
    }

    @Test
    void saleChecksBothStackThresholdsAndReversesOnlyConfirmedSavings() {
        var guard = harness.services().itemGuard();
        var values = harness.session().values();
        var settings = harness.kernel().services().get(Settings.class);
        List<Map<String, Object>> events = new ArrayList<>();
        harness.kernel().services().get(Triggers.class).listen(ItemProtection.SALE_BLOCKED, events::add);
        harness.prices().bazaar("GEM", 6_000, 5_000).npc("GEM", 1_000);
        var stack = item("{\"id\":\"GEM\"}", "Gem", 25);
        assertTrue(guard.check(stack, Action.SELL).isEmpty(), "100k is no reason to ask by default");
        settings.set(ItemProtection.SELL_MIN_LOSS, 100_000L);
        assertTrue(guard.check(item("{\"id\":\"GEM\"}", "Gem", 24), Action.SELL).isEmpty());
        settings.set(ItemProtection.SELL_RATIO, 0.2);
        assertTrue(guard.check(stack, Action.SELL).isEmpty());
        settings.reset(ItemProtection.SELL_RATIO);
        assertEquals("NPC pays 25k, worth ~125k", guard.check(stack, Action.SELL).orElseThrow());
        assertEquals(100_000.0, values.get(ItemProtection.SAVED).orElseThrow());
        assertEquals(List.of(Map.of("item", "Gem", "npc_price", 25_000.0, "value", 125_000.0)), events);
        assertTrue(guard.check(stack, Action.TRADE).isEmpty());
        assertTrue(guard.check(stack, Action.SALVAGE).isEmpty());
        assertTrue(guard.check(stack, Action.SELL).isEmpty());
        assertEquals(0.0, values.get(ItemProtection.SAVED).orElseThrow());
        assertEquals(1L, values.get(ItemProtection.BLOCKED).orElseThrow());
        settings.set(ItemProtection.SELL, false);
        assertTrue(guard.check(stack, Action.SELL).isEmpty());
    }

    @Test
    void sharedLocksAndIndependentConfirmations() {
        var guard = harness.services().itemGuard();
        var settings = harness.kernel().settings();
        var stack = item("{\"id\":\"GEM\"}", "Gem", 2);
        ItemLocks.toggle(settings, stack);
        assertEquals("GEM", settings.get(ItemProtection.LOCKED));
        assertEquals("🔒", harness.services().slotOverlays().decoration(stack, Optional.empty())
                .orElseThrow().text().orElseThrow());
        var protectionActions = EnumSet.complementOf(EnumSet.of(Action.CRAFT, Action.USE, Action.MOVE, Action.MENU, Action.CLOSE)); // Slot locks own MOVE; MENU is the Huntrap guard's, CLOSE Rabbit the Fish's.
        // USE belongs to the consumable guard: a locked item without consumable lore stays usable.
        assertTrue(guard.check(stack, Action.USE).isEmpty());
        assertTrue(guard.check(stack, Action.CRAFT).isEmpty());
        for (Action action : protectionActions) {
            assertEquals("locked", guard.check(stack, action).orElseThrow());
        }
        for (Action action : protectionActions) {
            assertTrue(guard.check(stack, action).isEmpty());
        }
        ItemLocks.toggle(settings, stack);
        assertTrue(guard.check(stack, Action.DROP).isEmpty());
        var unique = item("{\"id\":\"TOOL\",\"uuid\":\"one\"}", "Tool", 1);
        ItemLocks.toggle(settings, unique);
        assertTrue(guard.check(item("{\"id\":\"TOOL\",\"uuid\":\"two\"}", "Tool", 1), Action.DROP).isEmpty());
        assertTrue(guard.check(unique, Action.TRADE).isPresent());
    }

    @Test
    void salvageAndTradeUseRarityAndValueEvenWithoutNpcQuotes() {
        var guard = harness.services().itemGuard();
        var rare = item("{\"id\":\"TOOL\"}", "Tool", 1, "LEGENDARY SWORD");
        var costly = item("{\"id\":\"HYPERION\"}", "Hyperion", 1);
        assertTrue(guard.check(rare, Action.SALVAGE).isEmpty(), "rarity alone is no reason");
        assertTrue(guard.check(costly, Action.SALVAGE).isEmpty(), "SkyBlock has its own Confirm Salvage");
        assertTrue(guard.check(costly, Action.TRADE).isEmpty(), "both players accept a trade");
        harness.kernel().settings().set(ItemProtection.SALVAGE, true);
        harness.kernel().settings().set(ItemProtection.TRADE, true);
        harness.kernel().settings().set(ItemProtection.MIN_RARITY, "legendary");
        for (Action action : List.of(Action.SALVAGE, Action.TRADE)) {
            assertEquals("legendary item", guard.check(rare, action).orElseThrow());
            assertEquals("worth about 950M coins", guard.check(costly, action).orElseThrow());
        }
        harness.kernel().settings().set(ItemProtection.SALVAGE, false);
        harness.kernel().settings().set(ItemProtection.TRADE, false);
        assertTrue(guard.check(rare, Action.SALVAGE).isEmpty());
        assertTrue(guard.check(rare, Action.TRADE).isEmpty());
        ItemLocks.toggle(harness.kernel().settings(), rare);
        assertEquals("locked", guard.check(rare, Action.SALVAGE).orElseThrow(), "a lock always asks");
    }

    @Test
    void sellAllWarnsAboutFirstRiskAndConfirmsOnlyTheSameBatch() {
        var guard = harness.services().itemGuard();
        var values = harness.session().values();
        harness.kernel().settings().set(ItemProtection.SELL_MIN_LOSS, 100_000L);
        harness.prices().npc("HYPERION", 100_000).bazaar("GEM", 150_000, 110_000).npc("GEM", 10_000);
        var cheap = item("{\"id\":\"DIRT\"}", "Dirt", 1);
        var gem = item("{\"id\":\"GEM\"}", "Gem", 1);
        var sword = item("{\"id\":\"HYPERION\"}", "Hyperion", 1);
        assertTrue(guard.check(gem, Action.SELL).isPresent());
        assertTrue(guard.checkAll(List.of(gem), Action.SELL).isPresent());
        var batch = List.of(cheap, gem, sword);
        var warning = guard.checkAll(batch, Action.SELL).orElseThrow();
        assertEquals(gem, warning.item());
        assertEquals(2, warning.protectedStacks());
        assertEquals(950_200_000.0, values.get(ItemProtection.SAVED).orElseThrow());
        assertTrue(guard.checkAll(batch, Action.SELL).isEmpty());
        assertEquals(200_000.0, values.get(ItemProtection.SAVED).orElseThrow());
        assertEquals(3L, values.get(ItemProtection.BLOCKED).orElseThrow());
    }

    /** The default loss of a bad sale must not switch off a lower "Guard from". */
    @Test
    void aLowerLimitAlsoGuardsSales() {
        var guard = harness.services().itemGuard();
        harness.prices().bazaar("GEM", 510_000, 500_000).npc("GEM", 10);
        var gem = item("{\"id\":\"GEM\"}", "Gem", 1);
        assertTrue(guard.check(gem, Action.SELL).isEmpty(), "under a million");
        harness.kernel().settings().set(ItemProtection.MIN_VALUE, 200_000L);
        assertTrue(guard.check(gem, Action.SELL).isPresent());
        harness.prices().npc("GEM", 400_000);
        assertTrue(guard.check(item("{\"id\":\"GEM\"}", "Gem", 1), Action.SELL).isEmpty(), "nearly the full worth");
    }

    @Test
    void protectionByValueAndRarity() {
        var guard = harness.services().itemGuard();
        var drop = io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action.DROP;
        assertTrue(guard.check(item("{\"id\":\"HYPERION\",\"uuid\":\"u1\"}", "Hyperion", 1, "MYTHIC DUNGEON SWORD"), drop).isEmpty(),
                "SkyBlock asks about it itself");
        harness.kernel().settings().set(ItemProtection.DROP, true);
        assertEquals(Optional.of("worth about 950M coins"),
                guard.check(item("{\"id\":\"HYPERION\",\"uuid\":\"u1\"}", "Hyperion", 1, "MYTHIC DUNGEON SWORD"), drop));
        harness.kernel().settings().set(ItemProtection.MIN_RARITY, "legendary");
        assertEquals(Optional.of("legendary item"),
                guard.check(item("{\"id\":\"ASPECT_OF_THE_DRAGON\",\"uuid\":\"u2\"}", "AOTD", 1, "LEGENDARY SWORD"), drop));
        assertTrue(guard.check(item("{\"id\":\"ENCHANTED_DIAMOND\"}", "Enchanted Diamond", 1, "RARE"), drop).isEmpty());
        // A stack worth more than the limit in total is kept too: 64 x 160 is not, 10k is the limit here.
        harness.kernel().services().get(Settings.class).set(ItemProtection.MIN_VALUE, 10_000L);
        assertEquals(Optional.of("worth about 10.2k coins"),
                guard.check(item("{\"id\":\"ENCHANTED_DIAMOND\"}", "Enchanted Diamond", 64, "RARE"), drop));
    }

    @Test
    void bazaarOrders() {
        SkyblockItem outbid = item("{\"id\":\"ENCHANTED_DIAMOND\"}", "BUY Enchanted Diamond", 1,
                "Order amount: 64x", "Filled: 10/64 (15.6%)", "", "Price per unit: 150.0 coins");
        assertEquals("Outbid: best buy order 160", tooltip(outbid).get(0));
        assertTrue(harness.services().slotOverlays().decoration(outbid, Optional.empty()).orElseThrow()
                .highlight().isPresent());
        SkyblockItem best = item("{\"id\":\"ENCHANTED_DIAMOND\"}", "SELL Enchanted Diamond", 1,
                "Filled: 0/64", "Price per unit: 170.5 coins");
        assertEquals("Still the best price", tooltip(best).get(0));
        SkyblockItem filled = item("{\"id\":\"ENCHANTED_DIAMOND\"}", "BUY Enchanted Diamond", 1,
                "Filled: 64/64 100%!", "Price per unit: 1 coin");
        assertEquals("Filled: ready to claim", tooltip(filled).get(0));
    }

    @Test
    void estimatedValueWithItsParts() {
        harness.prices().bazaar("RECOMBOBULATOR_3000", 7_500_000, 7_000_000)
                .bazaar("HOT_POTATO_BOOK", 90_000, 80_000)
                .bazaar("FUMING_POTATO_BOOK", 1_100_000, 1_000_000)
                .bazaar("PERFECT_JASPER_GEM", 20_000_000, 18_000_000)
                .bazaar("FINE_SAPPHIRE_GEM", 30_000, 25_000);
        SkyblockItem hyperion = item("{\"id\":\"HYPERION\",\"rarity_upgrades\":1,\"hot_potato_count\":12,"
                + "\"enchantments\":{\"ultimate_wise\":5},"
                + "\"gems\":{\"COMBAT_0\":\"PERFECT\",\"COMBAT_0_gem\":\"JASPER\",\"SAPPHIRE_0\":\"FINE\"}}",
                "Hyperion", 1, "MYTHIC DUNGEON SWORD");
        List<String> lines = tooltip(hyperion);
        // Instant-buy prices at their resale shares: books 60 % of (10 × 90k + 2 × 1.1M), recombobulator 80 % of 7.5M.
        assertTrue(lines.contains("Est. value: 977.7M"), lines.toString());
        assertTrue(lines.contains("base 950M · gems 18M · recomb 6M · books 1.9M · ultimate 1.8M"), lines.toString());
        assertTrue(tooltip(item("{\"id\":\"HYPERION\"}", "Hyperion", 1)).stream().noneMatch(l -> l.startsWith("Est.")));
    }

    @Test
    void menuIconTexts() {
        var overlays = harness.services().slotOverlays();
        var skills = Optional.of(new io.github.maltenn.skyblockultimate.api.skyblock.Menu("your_skills", "Your Skills",
                Optional.empty(), 54, List.of()));
        var collections = Optional.of(new io.github.maltenn.skyblockultimate.api.skyblock.Menu("collection_category",
                "Farming Collections", Optional.empty(), 54, List.of()));
        var sack = Optional.of(new io.github.maltenn.skyblockultimate.api.skyblock.Menu("unknown", "Large Agronomy Sack",
                Optional.empty(), 54, List.of()));
        assertEquals(Optional.of("50"), overlays.iconDecoration("Farming L", List.of(), skills).flatMap(SlotDecoration::text));
        assertEquals(Optional.of("49"), overlays.iconDecoration("Combat XLIX", List.of(), skills).flatMap(SlotDecoration::text));
        assertEquals(Optional.of("9"), overlays.iconDecoration("Wheat IX", List.of(), collections).flatMap(SlotDecoration::text));
        // Live recording 2026-12-14: in Mining Collections the icon "Coal IX" has the id COAL, a boss icon has none.
        assertEquals(Optional.of("9"), overlays.decoration(item("{\"id\":\"COAL\"}", "Coal IX", 1), collections)
                .flatMap(SlotDecoration::text));
        assertTrue(overlays.decoration(item("{\"id\":\"COPPER_INGOT\"}", "Copper Ingot", 1), collections).isEmpty());
        assertEquals(Optional.of("1"), overlays.iconDecoration("Kuudra I", List.of(), collections).flatMap(SlotDecoration::text));
        assertTrue(overlays.iconDecoration("Close", List.of(), skills).isEmpty());
        assertEquals(Optional.of("6%"), overlays.iconDecoration("Wheat", List.of("Stored: 1,234/20.1k"), sack)
                .flatMap(SlotDecoration::text));
        assertEquals(Optional.of("3"), slotText(item("{\"id\":\"RUNE\",\"runes\":{\"MUSIC\":3}}", "Music Rune III", 1)));
    }

    @Test
    void npcValuation() {
        harness.prices().valuation(Valuation.NPC);
        var guard = harness.services().itemGuard();
        var drop = io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action.DROP;
        assertTrue(guard.check(item("{\"id\":\"HYPERION\",\"uuid\":\"u1\"}", "Hyperion", 1, "MYTHIC DUNGEON SWORD"), drop).isEmpty(),
                "SkyBlock asks about it itself");
        harness.kernel().settings().set(ItemProtection.DROP, true);
        assertEquals(Optional.of("worth about 950M coins"),
                guard.check(item("{\"id\":\"HYPERION\",\"uuid\":\"u1\"}", "Hyperion", 1, "MYTHIC DUNGEON SWORD"), drop));
    }
}
