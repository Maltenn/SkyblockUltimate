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
import io.github.maltenn.skyblockultimate.api.ui.Tone;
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

class CorpseProfitTest {
    private static final String END = "▬".repeat(64);
    private static final String SAVED = "LUCKY! Your Resourceful perk saved your key from being consumed!";
    private static final String FIRST = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Settings settings;
    private Tracker tracker;
    private Values values;
    private final List<Map<String, Object>> looted = new ArrayList<>();
    private final List<Map<String, Object>> valuable = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        island(MiningTab.MINESHAFT);
        values = replay.kernel().services().get(Values.class);
        settings = replay.kernel().services().get(Settings.class);
        tracker = replay.kernel().services().get(Trackers.class).tracker(Id.of("mining_corpse"));
        replay.services().triggers().listen(Id.of("mining.corpse_looted"), looted::add);
        replay.services().triggers().listen(Id.of("mining.corpse_valuable"), valuable::add);
        replay.prices().bazaar("UMBER_KEY", 38_000, 31_000).name("PLATE", "Umber Plate")
                .bazaar("PLATE", 250_000, 225_000).npc("PLATE", 100);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    private void island(String id) {
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, id, null));
    }

    private void chat(String line) {
        replay.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void loot(String type, String... items) {
        chat("  " + type + " CORPSE LOOT! ");
        for (String item : items) chat("    " + item);
        chat(END);
    }

    private long net() { return values.get(CorpseProfit.PROFIT).orElseThrow(); }

    @Test
    void buysKeyAndFreezesLoot() {
        loot("UMBER", "Umber Plate x2", "Glacite Powder x5,000", "+1,000 HOTM Experience");
        assertEquals(412_000L, net());
        assertEquals("Umber +412k", values.get(CorpseProfit.LAST).orElseThrow());
        assertEquals(412_000L, values.get(CorpseProfit.LAST_PROFIT).orElseThrow());
        assertEquals("Umber Plate 450k", values.get(CorpseProfit.TOP).orElseThrow());
        assertEquals(List.of(Map.of("type", "umber", "loot", 450_000L, "profit", 412_000L, "key_cost", 38_000L,
                "key_saved", false, "powder", 5000L, "items", 2L)), looted);
        assertEquals(List.of("chat [SBU] Umber corpse +412k"), replay.alerts());
        assertEquals(List.of("Umber Plate ×2  450k\nUmber Key −38k\nGlacite Powder +5k\nHotM XP +1k\nNet +412k"),
                replay.hovers());
        assertEquals(1000, tracker.session("hotm_xp"));
        replay.prices().bazaar("PLATE", 10, 5).bazaar("UMBER_KEY", 1, 1);
        now = now.plusSeconds(60);
        loot("LAPIS", "Umber Plate");
        assertEquals(412_100L, net());
        assertEquals(net() * 60, values.get(CorpseProfit.RATE).orElseThrow());
        assertTrue(valuable.isEmpty());
    }

    @Test
    void sellPricePowderAndResourceful() {
        settings.set(CorpseProfit.KEY_PRICE, "sell");
        settings.set(CorpseProfit.POWDER_COINS, 0.5);
        loot("UMBER", "Glacite Powder x5,000");
        assertEquals(-28_500L, net());
        assertTrue(hasTone(CorpseProfit.content(values), Tone.DANGER));
        replay.prices().bazaar("TUNGSTEN_KEY", 20, 10);
        chat(SAVED);
        loot("TUNGSTEN", "Glacite Powder x10");
        assertEquals(-28_495L, net());
        assertTrue(replay.hovers().getLast().contains("Tungsten Key saved"));
        assertEquals(true, looted.getLast().get("key_saved"));
        assertEquals("1 used · 1 saved · −31k", values.get(CorpseProfit.KEYS).orElseThrow());
        assertEquals(5010L, values.get(CorpseProfit.POWDER).orElseThrow());
    }

    @Test
    void unpricedItemsAndMissingKeysKeepOtherRewards() {
        replay.prices().bazaar("ENCHANTMENT_ICE_COLD_1", 150, 125);
        loot("LAPIS", "Onyx Crystal", "Enchanted Book (Ice Cold I)");
        assertEquals(125L, net());
        assertEquals(1, tracker.session("unpriced.Onyx Crystal"));
        assertTrue(replay.hovers().getFirst().startsWith("Enchanted Book (Ice Cold I)  125\nOnyx Crystal  no price"));
        loot("VANGUARD", "Umber Plate");
        assertEquals(225_125L, net());
        assertEquals(1, tracker.session("keys_unpriced.vanguard"));
        assertEquals("chat [SBU] Vanguard corpse price unknown", replay.alerts().getLast());
        assertTrue(replay.hovers().getLast().contains("Skeleton Key no price"));
        loot("MYSTERY", "Umber Plate");
        assertEquals(1, tracker.session("corpse_unknown"));
        assertEquals(450_125L, net());
    }

    @Test
    void priceFallbacksAndValuableThreshold() {
        replay.prices().name("SCUTE", "Frozen Scute").averageBin("SCUTE", 550_000, 100)
                .lowestBin("SCUTE", 1).name("A", "Alpha").averageBin("A", 0, 200).lowestBin("A", 1)
                .name("B", "Beta").lowestBin("B", 300).bazaar("TUNGSTEN_KEY", 0, 100);
        loot("TUNGSTEN", "Alpha", "Frozen Scute x2", "Beta");
        assertEquals(1_100_400L, net());
        assertEquals("Frozen Scute 1.1M · Beta 300 · Alpha 200", values.get(CorpseProfit.TOP).orElseThrow());
        assertEquals(List.of(Map.of("type", "tungsten", "item", "Frozen Scute", "count", 2L, "value", 1_100_000L)),
                valuable);
        assertTrue(replay.alerts().contains("title Frozen Scute!"));
        assertTrue(replay.alerts().contains("sound RARE"));
        settings.set(CorpseProfit.CHAT, false);
        settings.set(CorpseProfit.VALUABLE_ALERT, false);
        settings.set(CorpseProfit.VALUABLE, 200L);
        loot("LAPIS", "Alpha", "Beta");
        assertEquals(2, valuable.size());
        assertEquals(3, replay.alerts().size());
    }

    @Test
    void profileSwapClearsPendingStateAndResetKeepsAverages() {
        chat(FIRST);
        var average = CorpseProfit.key(CorpseType.UMBER, "average");
        assertTrue(values.get(average).isEmpty());
        loot("UMBER", "Umber Plate");
        loot("UMBER", "Umber Plate x3");
        assertEquals(412_000L, values.get(average).orElseThrow());
        chat("  UMBER CORPSE LOOT!");
        chat("    Umber Plate");
        chat(SAVED);
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17");
        chat(END);
        assertEquals(0L, values.get(CorpseProfit.TOTAL).orElseThrow());
        assertTrue(values.get(average).isEmpty());
        loot("UMBER", "Umber Plate");
        assertEquals(187_000L, net());
        chat(FIRST);
        assertEquals(824_000L, values.get(CorpseProfit.TOTAL).orElseThrow());
        loot("LAPIS", "Umber Plate");
        replay.services().triggers().fire(Id.of("mining.corpse_reset"), Map.of());
        assertEquals(0L, net());
        assertEquals(1_049_000L, values.get(CorpseProfit.TOTAL).orElseThrow());
        assertEquals(412_000L, values.get(average).orElseThrow());
        assertEquals(Element.EMPTY, CorpseProfit.content(values));
    }

    @Test
    void timeoutAndIslandVisibility() {
        assertEquals(Element.EMPTY, CorpseProfit.content(values));
        chat("  LAPIS CORPSE LOOT!");
        chat("    Umber Plate");
        now = now.plusSeconds(3);
        replay.ticks(5);
        chat(SAVED);
        island(MiningTab.DWARVEN_MINES);
        loot("UMBER", "Umber Plate");
        var card = CorpseProfit.content(values);
        assertTrue(hasTone(card, Tone.SUCCESS));
        String text = MiningTest.plain(card);
        assertTrue(text.contains("Profit +412k"), text);
        assertFalse(text.contains("/h"), "no rate before it is measured: " + text);
        assertTrue(text.contains("Lapis ×1 +225k"), text);
        assertTrue(text.contains("Umber ×1 +187k"), text);
        assertTrue(text.contains("Key cost −38k") && !text.contains("0 saved"), text);
        assertTrue(text.contains("Avg Umber +187k"), text);
        settings.set(CorpseProfit.ONLY_MINESHAFT, true);
        assertEquals(Element.EMPTY, CorpseProfit.content(values));
        island(MiningTab.MINESHAFT);
        assertEquals(card, CorpseProfit.content(values));
    }

    private static boolean hasTone(Element element, Tone tone) {
        return switch (element) {
            case Element.Text text -> text.spans().stream().anyMatch(s -> s.color().equals(tone.text()));
            case Element.Box box -> hasTone(box.child(), tone);
            case Element.Flow flow -> flow.children().stream().anyMatch(e -> hasTone(e, tone));
            default -> false;
        };
    }

    private void valuation(Valuation next) {
        replay.prices().valuation(next);
        replay.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
    }

    @Test
    void npcPricesWithoutKeyCostWhereNobodyTrades() {
        loot("UMBER", "Umber Plate");
        assertEquals(187_000L, net());
        valuation(Valuation.NPC);
        assertEquals(187_000L, net(), "booked loot keeps its value");
        loot("UMBER", "Umber Plate x2", "Onyx Crystal");
        assertEquals(187_200L, net());
        assertEquals("Umber +200 or more", values.get(CorpseProfit.LAST).orElseThrow());
        assertEquals("Umber Plate ×2  200\nOnyx Crystal  no price\nUmber Key used\nNet +200 or more", replay.hovers().getLast());
        assertEquals(0L, looted.getLast().get("key_cost"));
        assertEquals(0, tracker.session("keys_unpriced.umber"));
        String card = MiningTest.plain(CorpseProfit.content(values));
        assertTrue(card.contains("Profit +187k or more") && card.contains("Umber ×2 +187k or more"), card);
        assertTrue(card.contains("Key cost −38k") && card.contains("Avg Umber +94k or more"), card);
        loot("LAPIS", "Umber Plate");
        assertTrue(MiningTest.plain(CorpseProfit.content(values)).contains("Lapis ×1 +100"), "complete, so no mark");
        valuation(Valuation.MARKET);
        loot("UMBER", "Umber Plate");
        assertEquals(374_300L, net());
        assertEquals("Umber +187k", values.get(CorpseProfit.LAST).orElseThrow());
    }

    @Test
    void lootWithoutAnNpcPriceIsUnknownNotZero() {
        replay.prices().name("SCUTE", "Frozen Scute").lowestBin("SCUTE", 5e6);
        settings.set(CorpseProfit.KEY_PRICE, "sell");
        valuation(Valuation.NPC);
        chat(SAVED);
        loot("UMBER", "Frozen Scute");
        loot("UMBER", "Frozen Scute");
        assertEquals("chat [SBU] Umber corpse price unknown", replay.alerts().getLast());
        assertTrue(valuable.isEmpty());
        assertTrue(replay.alerts().stream().noneMatch(line -> line.startsWith("title") || line.startsWith("sound")));
        String card = MiningTest.plain(CorpseProfit.content(values));
        assertTrue(card.contains("Profit price unknown") && card.contains("Umber ×2 price unknown") && card.contains("Avg Umber price unknown"), card);
        assertTrue(card.contains("1 used · 1 saved"), card);
        assertFalse(card.contains("+0"), card);
    }

    @Test
    void anOpenBlockFollowsAProfileReadLate() {
        chat("  UMBER CORPSE LOOT!");
        chat("    Umber Plate");
        valuation(Valuation.NPC);
        chat(END);
        assertEquals(100L, net());
        // The warp as the server sends it: a new connection first, the profile lines later.
        replay.accept(new Facts.Connection(true));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        island(MiningTab.MINESHAFT);
        loot("UMBER", "Umber Plate");
        assertEquals(200L, net());
        replay.warp("mini2", MiningTab.MINESHAFT, "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
        loot("UMBER", "Umber Plate");
        assertEquals(0, tracker.total("key_cost.umber"));
        assertEquals(100L * Math.round(tracker.total("corpses.umber")), Math.round(tracker.total("coins")));
    }

    @Test
    void corpsesKeepTheirOddsAndTheLastTen() {
        var commands = replay.services().modCommands();
        assertEquals("No corpse looted yet on this profile", commands.run("corpses").text());
        for (int i = 0; i < 12; i++) {
            chat("  UMBER CORPSE LOOT! ");
            if (i == 3) chat("    Umber Plate x2");
            chat("    Glacite Jewel");
            chat(END);
        }
        chat("  LAPIS CORPSE LOOT! ");
        chat("    Glacite Jewel");
        chat(END);
        assertEquals("Lapis \u00d71 \u00b7 avg +0\nUmber \u00d712 \u00b7 avg \u2212500",
                commands.run("corpses").text().replace("avg 0", "avg +0"));
        assertEquals("Umber \u00d712 \u00b7 avg \u2212500\nUmber Plate \u00d72 \u00b7 1 in 12\nGlacite Jewel \u00d712 \u00b7 every time",
                commands.run("corpses umber").text());
        assertEquals(10, commands.run("corpses last").text().lines().count());
        assertTrue(commands.run("corpses last").text().startsWith("Lapis "));
        assertTrue(commands.suggest("corpses u").contains("corpses umber"));
        assertEquals("Use /sbu corpses [lapis|umber|tungsten|vanguard|last]", commands.run("corpses nope").text());
        replay.warp("mini9", MiningTab.DWARVEN_MINES, "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
    }
}
