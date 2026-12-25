package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NucleusProfitTest {
    private static final String FIRST = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String SECOND = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17";
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Settings settings;
    private Tracker tracker;
    private Values values;
    private final List<Map<String, Object>> runs = new ArrayList<>();
    private final List<Map<String, Object>> valuable = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        island("crystal_hollows");
        chat(FIRST);
        values = replay.kernel().services().get(Values.class);
        settings = replay.kernel().services().get(Settings.class);
        tracker = replay.kernel().services().get(Trackers.class).tracker(Id.of("mining_nucleus_profit"));
        replay.services().triggers().listen(Id.of("mining.nucleus_profit_run"), runs::add);
        replay.services().triggers().listen(Id.of("mining.nucleus_profit_valuable"), valuable::add);
        for (String part : NucleusCosts.PARTS) replay.prices().name(part, part).bazaar(part, 1000, 500);
        replay.prices().name("KEY", "Jungle Key").bazaar("KEY", 12000, 9000)
                .name("EGG", "Goblin Egg").bazaar("EGG", 2000, 1000)
                .name("PICK", "Pickonimbus 2000").bazaar("PICK", 500000, 420000)
                .bazaar("ENCHANTMENT_FORTUNE_4", 60000, 50000);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    private void island(String id) {
        replay.accept(new Facts.Location("mini12B", "SKYBLOCK", null, id, null));
    }

    private void chat(String line) {
        replay.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void loot(String... items) {
        chat("  CRYSTAL NUCLEUS LOOT BUNDLE");
        chat("  REWARDS");
        for (String item : items) chat("    " + item);
        chat("▬".repeat(64));
    }

    @Test
    void timedRunWithBothBundleMessages() {
        chat("  ✦ CRYSTAL FOUND (1/5)");
        chat("   Jade Crystal");
        chat(NucleusProfitPatterns.PROFESSOR.examples().get(4));
        chat(NucleusProfitPatterns.PROFESSOR.examples().get(6));
        now = now.plusSeconds(570);
        chat("You've earned a Crystal Loot Bundle!");
        assertEquals(1L, values.get(CrystalNucleus.RUNS).orElseThrow());
        now = now.plusSeconds(12);
        replay.ticks(5);
        assertTrue(values.get(NucleusProfit.WAITING).orElseThrow());
        assertNotEquals(Element.EMPTY, NucleusProfit.content(values));
        loot("3x Pickonimbus 2000", "Gemstone Powder x2,500", "+800 HOTM Experience");
        assertFalse(values.get(NucleusProfit.WAITING).orElseThrow());
        assertEquals(List.of(Map.of("profit", 1240000L, "loot", 1260000L, "cost", 20000L,
                "items", 3L, "seconds", 582L, "partial", false, "runs", 1L)), runs);
        assertEquals(1L, values.get(NucleusProfit.RUNS).orElseThrow());
        assertEquals(1240000L, values.get(NucleusProfit.PROFIT).orElseThrow());
        assertEquals(2500L, values.get(NucleusProfit.POWDER).orElseThrow());
        assertEquals(582L, values.get(NucleusProfit.AVERAGE_SECONDS).orElseThrow());
        assertEquals(Math.round(1240000 * 3600.0 / 582), values.get(NucleusProfit.RUN_PER_HOUR).orElseThrow());
        assertEquals(List.of("chat [SBU] Nucleus run +1.2M in 9:42"),
                replay.alerts().stream().filter(s -> s.startsWith("chat ")).toList());
        assertEquals(List.of("Pickonimbus 2000 ×3  1.3M\nJungle Key -12k\nRobot parts ×6 -6k\nGoblin Egg -2k"
                + "\nGemstone Powder +2.5k\nHotM XP +800\nRun 9:42\nNet +1.2M\nAverage +1.2M over 1 run"), replay.hovers());
        assertEquals(List.of(Map.of("item", "Pickonimbus 2000", "value", 1260000L, "count", 3L)), valuable);
        assertTrue(replay.alerts().contains("title Pickonimbus 2000!"));
        assertTrue(replay.alerts().contains("sound RARE"));
        // #314 counts each BUNDLE match independently. Profit counts only the loot block.
        assertEquals(2L, values.get(CrystalNucleus.RUNS).orElseThrow());
    }

    @Test
    void bannerAloneCountsOnceInBothTrackers() {
        loot("Pickonimbus 2000");
        assertEquals(1L, values.get(CrystalNucleus.RUNS).orElseThrow());
        assertEquals(1L, values.get(NucleusProfit.RUNS).orElseThrow());
    }

    @Test
    void apparatusAndPowderUseSettingsAtLoot() {
        settings.set(NucleusProfit.POWDER_COINS, 0.5);
        settings.set(NucleusProfit.COST_PRICE, "sell");
        replay.prices().name("APP", "Precursor Apparatus").bazaar("APP", 40000, 30000);
        chat(NucleusProfitPatterns.PROFESSOR.examples().getLast());
        loot("Mithril Powder x2,500");
        assertEquals(40000L, values.get(NucleusProfit.COST).orElseThrow());
        assertEquals(-38750L, values.get(NucleusProfit.PROFIT).orElseThrow());
        settings.set(NucleusProfit.POWDER_COINS, 0.0);
        loot();
        assertEquals(53000L, values.get(NucleusProfit.COST).orElseThrow());
        assertEquals(-51750L, values.get(NucleusProfit.PROFIT).orElseThrow());
    }

    @Test
    void heldBookDoesNotRepriceOtherDrops() {
        loot("Pickonimbus 2000", "Enchanted Book");
        assertTrue(runs.isEmpty());
        assertEquals(0L, values.get(NucleusProfit.RUNS).orElseThrow());
        replay.prices().bazaar("PICK", 2, 1);
        replay.kernel().events().post(new ItemGained("BOOK", "ENCHANTMENT_FORTUNE_4", "Enchanted Book", 1));
        assertEquals(450000L, values.get(NucleusProfit.PROFIT).orElseThrow());
        assertEquals("", values.get(NucleusProfit.UNPRICED).orElseThrow());
        assertEquals(1, tracker.total("drops.ENCHANTMENT_FORTUNE_4"));
        loot("Pickonimbus 2000");
        assertEquals(430001L, values.get(NucleusProfit.PROFIT).orElseThrow());
        assertTrue(values.get(NucleusProfit.RUN_SECONDS).isEmpty());
    }

    @Test
    void bookTimeoutAndLeavingIsland() {
        loot("Enchanted Book");
        now = now.plusSeconds(15);
        replay.ticks(5);
        assertEquals(true, runs.getFirst().get("partial"));
        assertEquals("Enchanted Book", values.get(NucleusProfit.UNPRICED).orElseThrow());
        loot("Enchanted Book");
        island("mining_3");
        assertEquals(2, runs.size());
        loot("Pickonimbus 2000");
        assertEquals(2, runs.size());
        assertEquals(2, tracker.total("runs"));
    }

    @Test
    void switchesAndArea() {
        settings.set(NucleusProfit.CHAT, false);
        settings.set(NucleusProfit.VALUABLE_ALERT, false);
        settings.set(NucleusProfit.ONLY_NUCLEUS, true);
        loot("Pickonimbus 2000 x3");
        assertTrue(replay.alerts().isEmpty());
        assertEquals(1, valuable.size());
        assertEquals(1, runs.size());
        assertEquals(Element.EMPTY, NucleusProfit.content(values));
        replay.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 mini12B"), GameText.of("⏣ Crystal Nucleus"))));
        assertNotEquals(Element.EMPTY, NucleusProfit.content(values));
    }

    @Test
    void resetAndProfileSwap() {
        loot("Pickonimbus 2000");
        replay.services().triggers().fire(Id.of("mining.nucleus_profit_reset"), Map.of());
        assertEquals(0L, values.get(NucleusProfit.RUNS).orElseThrow());
        assertTrue(values.get(NucleusProfit.PER_RUN).isEmpty());
        assertEquals(400000L, values.get(NucleusProfit.BEST).orElseThrow());
        assertEquals(400000L, values.get(NucleusProfit.AVERAGE).orElseThrow());
        loot("Enchanted Book");
        chat(SECOND);
        assertEquals(2, runs.size());
        assertEquals(0L, values.get(NucleusProfit.RUNS_TOTAL).orElseThrow());
        assertTrue(values.get(NucleusProfit.BEST).isEmpty());
        chat(FIRST);
        assertEquals(2L, values.get(NucleusProfit.RUNS_TOTAL).orElseThrow());
        assertEquals(190000L, values.get(NucleusProfit.AVERAGE).orElseThrow());
        assertEquals(0L, values.get(NucleusProfit.RUNS).orElseThrow());
    }

    private void valuation(Valuation next) {
        replay.prices().valuation(next);
        replay.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
    }

    @Test
    void npcPricesAndAWaitingBookFollowALateProfile() {
        loot("Pickonimbus 2000", "Enchanted Book");
        assertEquals(400000L, tracker.session("coins"));
        valuation(Valuation.NPC);
        replay.kernel().events().post(new ItemGained("BOOK", "ENCHANTMENT_FORTUNE_4", "Enchanted Book", 1));
        assertEquals(400000L, values.get(NucleusProfit.PROFIT).orElseThrow(), "the rest keeps its market value");
        assertEquals("+400k or more", values.get(NucleusProfit.LAST).orElseThrow());
        replay.prices().npc("PICK", 5000);
        loot("Pickonimbus 2000");
        assertEquals(405000L, values.get(NucleusProfit.PROFIT).orElseThrow());
        assertEquals("+5k", values.get(NucleusProfit.LAST).orElseThrow());
        String card = MiningTest.plain(NucleusProfit.content(values));
        assertTrue(card.contains("Profit +405k or more") && card.contains("Avg all time +"), card);
    }

    @Test
    void aRunWithoutNpcPricesIsUnknownNotZero() {
        valuation(Valuation.NPC);
        loot("Pickonimbus 2000");
        assertTrue(replay.alerts().contains("chat [SBU] Nucleus run price unknown"), replay.alerts().toString());
        assertTrue(replay.hovers().getLast().endsWith("Net price unknown\nAverage price unknown over 1 run"), replay.hovers().toString());
        String card = MiningTest.plain(NucleusProfit.content(values));
        assertTrue(card.contains("Profit price unknown") && !card.contains("Cost") && !card.contains("Best run"), card);
        replay.warp("mini2", "crystal_hollows", "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
        assertEquals(0, tracker.total("cost"));
    }

    @Test
    void whatBalDropsCountsWithTheRuns() {
        replay.prices().bazaar("ATTRIBUTE_SHARD_DEEP_TECHNIQUE;1", 90_000, 80_000).lowestBin("BAL;4", 9_000_000);
        loot("Pickonimbus 2000");
        long run = values.get(NucleusProfit.PROFIT).orElseThrow();
        chat("You caught x2 Bal Shards!");
        assertEquals(run + 160_000, values.get(NucleusProfit.PROFIT).orElseThrow());
        replay.kernel().events().post(new ItemGained("PET", "BAL;4", "[Lvl 1] Bal", 1));
        assertEquals(run + 9_160_000, values.get(NucleusProfit.PROFIT).orElseThrow());
        assertTrue(values.get(NucleusProfit.TOP).orElseThrow().startsWith("Legendary Bal 9"));
        assertEquals(1L, values.get(NucleusProfit.RUNS).orElseThrow());
        assertEquals("Nucleus \u00d71 \u00b7 avg +" + MiningTab.compact(run) + "\nPickonimbus 2000 \u00d71 \u00b7 every time",
                replay.services().modCommands().run("nucleus").text());
    }
}
