package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HotmCostTest {
    @Test
    void powderStartsAfterUnlockAndEndsAtTheDisplayedCap() {
        // Small lore caps make every term auditable. Cubes and fourth powers of 3, 4, 5, 6.
        check("Mining Speed", 27, 64, 125, 216);
        check("Gem Lover", 81, 256, 625, 1296);
        check("Surveyor", 81, 256, 625, 1296);
    }

    private static void check(String name, long a, long b, long c, long d) {
        long[] paid = {0, 0, a, a + b, a + b + c, a + b + c + d};
        for (int level = 0; level <= 5; level++) {
            var plan = HotmCosts.plan(HotmPerk.read(name, List.of("Level " + level + "/5")));
            assertEquals(paid[level], plan.spent());
            assertEquals(paid[5] - paid[level], plan.toMax());
            if (level == 0) {
                assertEquals(new HotmPerk.Cost(1, HotmCosts.TOKEN), plan.next());
            } else if (level < 5) {
                assertEquals(paid[level + 1] - paid[level], plan.next().amount());
            } else {
                assertTrue(plan.remaining().isEmpty());
                assertEquals("100%", plan.percent());
            }
        }
    }

    @Test
    void bonusIsUnpaidAndLorePriceIsCountedOnce() {
        var perk = HotmPerk.read("Mining Speed", List.of("Level 2/5 (+1)", "Cost: 70 Mithril Powder"));
        var plan = HotmCosts.plan(HotmPerk.restore(perk.name(), perk.saved()));
        assertEquals(27, plan.spent());
        assertEquals(70, plan.next().amount());
        assertEquals(70 + 125 + 216, plan.toMax());
        assertEquals("2", plan.affordable(Map.of("Mithril Powder", 195L)));
        assertEquals("1", plan.affordable(Map.of("Mithril Powder", 194L)));
        assertEquals("?", plan.affordable(Map.of()));
        assertFalse(HotmCosts.plan(HotmPerk.read("New Perk", List.of("Level 3/5"))).known());
    }

    @Test
    void bonusAboveCapAndLockedUnlockAreNeverPowderSteps() {
        var maxed = HotmCosts.plan(HotmPerk.read("Mining Speed", List.of("Level 6/5")));
        assertEquals(432, maxed.spent());
        assertEquals(0, maxed.toMax());
        var locked = HotmCosts.plan(HotmPerk.read("Mining Speed",
                List.of("Click to unlock!", "Cost: 1 Token of the Mountain")));
        assertEquals(0, locked.spent());
        assertEquals(50, locked.remaining().size());
        assertEquals("0", locked.affordable(Map.of(HotmCosts.TOKEN, 0L)));
        assertEquals("2", locked.affordable(Map.of(HotmCosts.TOKEN, 1L, "Mithril Powder", 27L)));
        // A tier 3 player with a spare token rests on a tier 10 perk.
        var far = HotmCosts.plan(HotmPerk.read("Mining Master", List.of("Requires Tier 10")));
        String card = MiningTest.plain(HotmCost.hover(far, Map.of(HotmCosts.TOKEN, 1L, "Glacite Powder", 90_000L), 5));
        assertTrue(card.contains("Next level 1 Token"), card);
        assertFalse(card.contains("afford"), card);
        // The menu itself offers the click: the token in hand buys it.
        card = MiningTest.plain(HotmCost.hover(locked, Map.of(HotmCosts.TOKEN, 1L, "Mithril Powder", 27L), 5));
        assertTrue(card.contains("You can afford 2 levels"), card);
        assertFalse(MiningTest.plain(HotmCost.hover(locked, Map.of(HotmCosts.TOKEN, 0L), 5)).contains("afford"));
        var both = HotmCosts.plan(HotmPerk.read("Mining Speed",
                List.of("Requires Tier 5", "Click to unlock!", "Cost: 1 Token of the Mountain")));
        assertFalse(MiningTest.plain(HotmCost.hover(both, Map.of(HotmCosts.TOKEN, 1L), 5)).contains("afford"));
        var saved = HotmPerk.read("Mining Speed", List.of("Click to unlock!", "Cost: 1 Token of the Mountain"));
        assertFalse(HotmPerk.restore(saved.name(), saved.saved()).unlockable(), "a save does not know it");
    }

    @Test
    void pagesSharePricesAndResetDropsThem(@TempDir Path folder) {
        var harness = start(folder);
        var values = harness.kernel().services().get(Values.class);
        open(harness, List.of(icon(1, "Mining Speed", "Level 2/5", "Cost: 70 Mithril Powder")));
        open(harness, List.of(icon(2, "Mining Fortune", "Level 1/50"),
                icon(3, "Reset Heart of the Mountain", "- 3 Token of the Mountain")));
        assertEquals("Mining Speed L2 expected 64 Mithril Powder, saw 70 Mithril Powder",
                values.get(HotmCost.MISMATCH).orElseThrow());
        assertEquals("Mining Fortune 28 Mithril Powder\nMining Speed 70 Mithril Powder",
                values.get(HotmCost.CHEAPEST).orElseThrow());
        assertTrue(values.get(Id.of("mining.hotm_spent_mithril")).isEmpty());
        assertTrue(values.get(HotmCost.REFUND).orElseThrow().contains("Mithril ?"));
        var plan = HotmCosts.plan(values.get(Hotm.TREE).orElseThrow().perks().get("Mining Fortune"));
        var plans = Map.of(plan.name(), plan);
        String panel = MiningTest.plain(HotmCost.panel(values, HotmCost.ranked(plans), new java.util.IdentityHashMap<>()));
        assertTrue(panel.contains("Mining Fortune 28 Mithril"), panel);
        assertFalse(panel.contains("Tokens 3") || panel.contains("To max"), panel);
        String back = MiningTest.plain(HotmCost.returns(values, plans));
        assertTrue(back.contains("Tokens 3") && back.contains("Open every page once"), back);
        assertFalse(panel.contains("Next 2") || panel.contains("Spent"), panel);
        String card = MiningTest.plain(HotmCost.hover(plan, Map.of(), 2));
        assertTrue(card.contains("Next 2 levels 96"), card);
        assertFalse(card.contains("afford"), card);
        harness.accept(new Facts.Chat(GameText.of(
                "Reset your Heart of the Mountain! Your Perks and Abilities have been reset."), false));
        assertEquals("?", values.get(HotmCost.CHEAPEST).orElseThrow());
    }

    @Test
    void theCardTellsWhatOnePerkCosts() {
        var plan = HotmCosts.plan(HotmPerk.read("Mining Speed", List.of("Level 2/5")));
        String card = MiningTest.plain(HotmCost.hover(plan, Map.of("Mithril Powder", 190L), 2));
        for (String part : List.of("Mining Speed", "2/5", "Next level 64 Mithril", "Next 2 levels 189", "To max 405",
                "Spent 1 Token + 27 Mithril · 6%", "You can afford 2 levels")) {
            assertTrue(card.contains(part), card);
        }
        assertFalse(MiningTest.plain(HotmCost.hover(plan, Map.of("Mithril Powder", 63L), 2)).contains("afford"));
        var dearer = HotmCosts.plan(HotmPerk.read("Mining Speed", List.of("Level 2/5", "Cost: 70 Mithril Powder")));
        card = MiningTest.plain(HotmCost.hover(dearer, Map.of(), 2));
        assertTrue(card.contains("Next level 70 Mithril") && card.contains("The game asks another price"), card);
        var maxed = HotmCosts.plan(HotmPerk.read("Mining Speed", List.of("Level 5/5")));
        card = MiningTest.plain(HotmCost.hover(maxed, Map.of(), 2));
        assertTrue(card.contains("5/5") && card.contains("100%") && !card.contains("Next"), card);
        var unknown = HotmCosts.plan(HotmPerk.read("Mining Speed", List.of("Something else")));
        assertTrue(MiningTest.plain(HotmCost.hover(unknown, Map.of(), 2)).contains("Level not known yet"));
    }

    @Test
    void documentedTotalsIncludeCoreButRefundDoesNot(@TempDir Path folder) {
        var harness = start(folder);
        var values = harness.kernel().services().get(Values.class);
        List<SlotItem> icons = new ArrayList<>();
        HotmCosts.RULES.forEach((name, rule) -> icons.add(icon(icons.size(), name, "Level 0/" + rule.cap())));
        open(harness, icons);
        assertEquals(12_808_220L, values.get(Id.of("mining.hotm_to_max_mithril")).orElseThrow());
        assertEquals(32_550_666L, values.get(Id.of("mining.hotm_to_max_gemstone")).orElseThrow());
        assertEquals(37_479_533L, values.get(Id.of("mining.hotm_to_max_glacite")).orElseThrow());
        open(harness, List.of(icon(1, "Mining Speed", "Level 2/50"), icon(2, HotmCosts.CORE, "Level 10"),
                icon(3, "Heart of the Mountain", "Tokens Spent: 1")));
        assertEquals(150_027L, values.get(Id.of("mining.hotm_spent_mithril")).orElseThrow());
        assertEquals(1_400_000L, values.get(Id.of("mining.hotm_spent_gemstone")).orElseThrow());
        assertEquals(3_000_000L, values.get(Id.of("mining.hotm_spent_glacite")).orElseThrow());
        assertEquals("Mithril 27, Gemstone 0, Glacite 0, Tokens 1", values.get(HotmCost.REFUND).orElseThrow());
    }

    private static ReplayHarness start(Path folder) {
        var harness = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini12B", "SKYBLOCK", null, MiningTab.DWARVEN_MINES, null));
        return harness;
    }

    private static SlotItem icon(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:stone", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private static Menu open(ReplayHarness harness, List<SlotItem> icons) {
        harness.accept(new Facts.MenuOpened(1, GameText.of("Heart of the Mountain"), 54));
        harness.accept(new Facts.MenuContents(1, icons));
        return harness.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    /** Blue Cheese Goblin Omelette: every perk is shown one level above the paid one, its price is not. */
    @Test
    void aLevelLentByTheOmeletteIsNotPaid() {
        var perk = HotmPerk.read("Mining Speed", List.of("Level 3/5", "Cost: 64 Mithril Powder"));
        var plan = HotmCosts.plan(perk);
        assertEquals("", plan.mismatch());
        assertEquals(27, plan.spent());
        assertEquals(64, plan.next().amount());
        assertEquals(3, perk.level(), "the perk works at the level shown");
        var last = HotmPerk.read("Mining Speed", List.of("Level 5/5", "Cost: 216 Mithril Powder"));
        assertFalse(last.maxed());
        assertEquals(27 + 64 + 125, HotmCosts.plan(last).spent());
        assertEquals(216, HotmCosts.plan(last).toMax());
        assertTrue(HotmPerk.read("Mining Speed", List.of("Level 5/5")).maxed());
        assertTrue(HotmPerk.read("Mining Speed", List.of("Level 6/5")).maxed());
    }
}
