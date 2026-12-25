package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;


import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GemProfitTest {
    private ReplayHarness game;
    private Instant now = Instant.EPOCH;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.prices().bazaar("ROUGH_RUBY_GEM", 5, 2).bazaar("FLAWED_RUBY_GEM", 500, 240)
                .bazaar("ROUGH_JADE_GEM", 4, 1).npc("ROUGH_RUBY_GEM", 1);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location(MiningTab.CRYSTAL_HOLLOWS);
        values.publish(SkyblockValues.HELD_ITEM).set(item("DRILL", "Drill", 1, "DRILL"));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private static SkyblockItem item(String id, String name, int count, String type) {
        return new SkyblockItem(id, Optional.empty(), name, List.of(), count, Optional.empty(), type, false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void sack(String... lines) {
        game.kernel().events().post(new ChatReceived("[Sacks] +12 items. (Last 30s.)", List.of(lines)));
    }

    private void inventory(SkyblockItem... items) {
        var slots = new java.util.HashMap<Integer, SkyblockItem>();
        for (int i = 0; i < items.length; i++) slots.put(i, items[i]);
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    private List<Map<String, Object>> listen(String trigger) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("mining.gem_" + trigger), events::add);
        return events;
    }

    private Object value(String suffix) {
        return values.get(Id.of("mining.gem_" + suffix)).orElseThrow();
    }

    private void powder(int amount) {
        var entries = List.of("               Info", "Area: Dwarven Mines", " Server: mini12B",
                "Powders:", " Gemstone: " + amount);
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries.stream().map(GameText::of).toList()));
    }

    @Test
    void optionalPowderAndIndependentReset() {
        powder(100);
        advance(60);
        powder(200);
        assertEquals(0L, value("profit"));
        settings.set(GemProfit.POWDER_COINS, 0.5);
        assertEquals(50L, value("profit"));
        game.services().triggers().fire(Id.of("mining.gem_reset"), Map.of());
        assertEquals(0L, value("profit"));
        assertEquals(100L, values.get(Powder.Type.GEMSTONE.session()).orElseThrow());
    }

    private List<Element> rows() {
        return ((Element.Flow) ((Element.Box) GemProfit.content(values)).child()).children();
    }

    @Test
    void mixedSackRevaluesAndShowsPartial() {
        sack(" +1,200 ❤ Rough Ruby Gemstone (Gemstone Sack)\n+2 Flawed Jade Gemstone (Gemstone Sack)",
                "+2 Coal (Mining Sack)", "and 4 other items");
        assertEquals(1360L, value("rough"));
        assertEquals(3760L, value("profit"));
        assertEquals(160L, value("jade_coins"));
        assertEquals("Ruby 3.6k · Jade 160", value("top"));
        assertEquals(true, value("partial"));
        assertTrue(rows().contains(Ui.chip("Some gems not counted", Tone.WARNING)));
        assertTrue(rows().contains(Ui.row("Ruby", "3.6k")));
        assertTrue(rows().contains(Ui.row("Profit", Span.of("+3.8k", Tone.SUCCESS.text()),
                Span.of("", ThemeTokens.HUD_LABEL))));
        settings.set(GemProfit.SELL_TIER, "rough");
        assertEquals(2560L, value("profit"));
        settings.set(GemProfit.PRICE_SOURCE, "sell_order");
        assertEquals(6640L, value("profit"));
        game.prices().bazaar("ROUGH_JADE_GEM", 5, 1);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(6800L, value("profit"));
    }

    @Test
    void emptyHoverAndUnpriced() {
        sack();
        assertEquals(true, value("partial"));
        assertEquals(0L, value("rough"));
        sack("+1 Perfect Onyx Gemstone (Gemstone Sack)", "+1 Fine Amber Gemstone (Gemstone Sack)");
        assertEquals(6400L, value("rough"));
        assertEquals("Amber, Perfect skipped", value("unpriced"));
        assertTrue(values.get(Id.of("mining.gem_amber_coins")).isEmpty());
        assertEquals(0L, value("profit"));
    }

    @Test
    void pristineCountsOnlyWhenItemsArrive() {
        var events = listen("pristine");
        inventory();
        chat("PRISTINE! You found ❈ Flawed Ruby Gemstone x2!");
        assertEquals(List.of(Map.of("gem", "Ruby", "count", 2L, "value", 480L)), events);
        assertEquals(1L, value("pristine"));
        assertEquals(0L, value("profit"));
        inventory(item("OTHER", "❤ Flawed Ruby Gemstone", 2, ""), item("ROUGH_JADE_GEM", "", 40, ""));
        assertEquals(480L + 40, value("profit"));
        assertEquals(80.0, value("pristine_share"));
        advance(61);
        assertEquals(0L, value("missed"));
        chat("PRISTINE! You found Flawed Citrine Gemstone x3!");
        assertFalse(events.getLast().containsKey("value"));
        advance(61);
        assertEquals(3L, value("missed"));
        assertEquals(80.0, value("pristine_share"));
        assertEquals(true, value("partial"));
    }

    /** Pings for these sizes, each hit well after the last. */
    private List<Integer> heard(int... counts) {
        var heard = new ArrayList<Integer>();
        for (int count : counts) {
            now = now.plusSeconds(5);
            if (pings(count) > 0) heard.add(count);
        }
        return heard;
    }

    private long pings(int count) {
        long before = sounds();
        chat("PRISTINE! You found ❤ Flawed Ruby Gemstone x" + count + "!");
        return sounds() - before;
    }

    private long sounds() {
        return game.alerts().stream().filter("sound PING"::equals).count();
    }

    private void mayor(String perk, boolean asMinister) {
        var perks = List.of(new Election.Perk(perk, ""));
        game.election(Optional.of(new Election.Snapshot("Cole", "mining", asMinister ? List.of() : perks,
                asMinister ? Optional.of(new Election.Minister("Cole", perks.getFirst())) : Optional.empty(),
                500, now, List.of(), false)));
    }

    private void date(SkyblockDate.Season season, int day) {
        now = SkyblockCalendar.startOf(500, new SkyblockDate(season, day));
    }

    @Test
    void pristineSoundIsOffAndFollowsTheLowerLimit() {
        assertEquals(List.of(), heard(20));
        settings.set(GemProfit.PRISTINE_ALERT, true);
        assertEquals(List.of(1, 20), heard(1, 20));
        settings.set(GemProfit.PRISTINE_MIN, 20L);
        assertEquals(List.of(20, 21), heard(19, 20, 21));
    }

    @Test
    void listedPristineSizesReplaceTheLowerLimit() {
        settings.set(GemProfit.PRISTINE_ALERT, true);
        settings.set(GemProfit.PRISTINE_MIN, 22L);
        settings.set(GemProfit.PRISTINE_SIZES, "3, 20,24");
        assertEquals(List.of(3, 20, 24), heard(3, 19, 20, 22, 24, 27, 30, 40, 48));
        settings.set(GemProfit.PRISTINE_SIZES, "x, 20x, -3, 0, , 99999999999999999999, 16;18");
        assertEquals(List.of(16, 18), heard(3, 16, 18, 20, 30));
        settings.set(GemProfit.PRISTINE_SIZES, "none");
        assertEquals(List.of(22, 30), heard(16, 22, 30));
        settings.set(GemProfit.PRISTINE_SIZES, "");
        assertEquals(List.of(22), heard(16, 22));
    }

    /** Patch 0.27.2 took the double drops away: a Fiesta lasts the whole term and gives Fortune instead. */
    @Test
    void aMiningFiestaLeavesTheSizesAlone() {
        settings.set(GemProfit.PRISTINE_ALERT, true);
        settings.set(GemProfit.PRISTINE_SIZES, "20");
        for (boolean minister : List.of(false, true)) {
            date(SkyblockDate.Season.SUMMER, minister ? 5 : 3);
            mayor("Mining Fiesta", minister);
            assertEquals(List.of(20), heard(20, 40));
        }
        advance(60);
        chat("MINING FIESTA STARTED!");
        assertEquals(List.of(20), heard(20, 40));
    }

    @Test
    void oneSoundPerPristineBurst() {
        settings.set(GemProfit.PRISTINE_ALERT, true);
        settings.set(GemProfit.PRISTINE_SIZES, "20");
        assertEquals(0, pings(5));
        assertEquals(1, pings(20));
        assertEquals(0, pings(20));
        now = now.plusMillis(GemProfit.BURST_MILLIS - 1);
        assertEquals(0, pings(20));
        now = now.plusMillis(1);
        assertEquals(1, pings(20));
        assertEquals(5L, value("pristine"));
    }

    @Test
    void profilesTravelResetAndWithdrawals() {
        String first = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
        chat(first);
        inventory();
        inventory(item("ROUGH_RUBY_GEM", "", 20, ""));
        sack("-10 Rough Ruby Gemstone (Gemstone Sack)");
        assertEquals(30L, value("profit"));
        location(MiningTab.MINESHAFT);
        inventory(item("ROUGH_RUBY_GEM", "", 60, ""));
        assertEquals(30L, value("profit"));
        game.services().triggers().fire(Id.of("mining.gem_reset"), Map.of());
        assertEquals(0L, value("profit"));
        assertEquals(30L, value("profit_total"));
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17");
        assertEquals(0L, value("profit_total"));
        chat(first);
        assertEquals(30L, value("profit_total"));
    }

    private void menu(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuClosed(1));
    }

    /** The inventory is only read with menus closed, so the first reading after one holds what came out of it. */
    @Test
    void gemsTakenOutOfAMenuAreNotMined() {
        inventory(item("ROUGH_RUBY_GEM", "", 10, ""));
        menu("Bazaar ➜ Gemstones");
        inventory(item("ROUGH_RUBY_GEM", "", 74, ""));
        assertEquals(0L, value("profit"));
        inventory(item("ROUGH_RUBY_GEM", "", 80, ""));
        assertEquals(6L, value("rough"));
        // Bought and mined gems going into the sack are not mined again.
        inventory();
        sack("+80 Rough Ruby Gemstone (Gemstone Sack)");
        assertEquals(6L, value("rough"));
    }

    @Test
    void takingGemsOutOfTheSackMenuKeepsWhatWasMined() {
        inventory();
        inventory(item("ROUGH_RUBY_GEM", "", 20, ""));
        menu("Gemstone Sack");
        inventory(item("ROUGH_RUBY_GEM", "", 60, ""));
        sack("-40 Rough Ruby Gemstone (Gemstone Sack)");
        assertEquals(20L, value("rough"));
        inventory(item("ROUGH_RUBY_GEM", "", 63, ""));
        assertEquals(23L, value("rough"));
        // The other way round: the sack line came while the menu was still open.
        sack("-7 Rough Ruby Gemstone (Gemstone Sack)");
        menu("Gemstone Sack");
        inventory(item("ROUGH_RUBY_GEM", "", 70, ""));
        assertEquals(23L, value("rough"));
    }

    @Test
    void crossingsAndPauseOnce() {
        var pauses = listen("paused");
        var marks = listen("milestone");
        settings.set(GemProfit.MILESTONE_EVERY, 10L);
        advance(90);
        assertTrue(pauses.isEmpty());
        game.kernel().events().post(new BlockBroken("minecraft:red_stained_glass_pane", new Vec3(0, 0, 0), 0));
        for (int i = 0; i < 4; i++) {
            if (i > 0) advance(20);
            sack("+2 Rough Ruby Gemstone (Gemstone Sack)");
        }
        assertEquals(8.0, value("per_block"));
        assertEquals(List.of(Map.of("coins", 10L), Map.of("coins", 20L)), marks);
        assertEquals(1440L, value("profit_per_hour"));
        assertEquals(1080L, value("profit_live"));
        advance(31);
        advance(5);
        assertTrue(values.get(GemProfit.PROFIT_LIVE).isEmpty());
        assertTrue(rows().contains(Ui.chip("Paused", Tone.NEUTRAL)));
        // Tracker.activeTime includes the elapsed gap until its own idle cutoff.
        assertEquals(List.of(Map.of("coins_per_hour", Math.round(24 * 3600.0 / 91), "session", 24L)), pauses);
    }

    private void valuation(Valuation next) {
        game.prices().valuation(next);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
    }

    @Test
    void automaticFollowsTheProfileWhileRunning() {
        game.prices().npc("FLAWED_RUBY_GEM", 80);
        sack("+100 Rough Ruby Gemstone (Gemstone Sack)\n+10 Rough Jade Gemstone (Gemstone Sack)");
        assertEquals("insta_sell", value("price_source"));
        assertEquals(310L, value("profit"));
        assertEquals(false, value("partial"));
        valuation(Valuation.NPC);
        assertEquals("npc", value("price_source"));
        assertEquals(100L, value("profit"));
        assertEquals("Ruby → Rough · pays 1 per rough gem", value("sell_advice"));
        // Jade has no NPC price here: named as missing, neither 0 nor its Bazaar price.
        assertEquals("Jade", value("unpriced"));
        assertTrue(values.get(Id.of("mining.gem_jade_coins")).isEmpty());
        assertTrue(rows().contains(Ui.chip("Some gems not counted", Tone.WARNING)));
        var procs = listen("pristine");
        chat("PRISTINE! You found ❤ Flawed Ruby Gemstone x2!");
        assertEquals(160L, procs.getFirst().get("value"));
        settings.set(GemProfit.PRICE_SOURCE, "sell_order");
        assertEquals("sell_order", value("price_source"));
        assertEquals("auto", GemProfit.PRICE_SOURCE.defaultValue());
        settings.reset(GemProfit.PRICE_SOURCE);
        valuation(Valuation.MARKET);
        assertEquals(310L, value("profit"));
    }

    @Test
    void aSavedSourceStaysAChoiceOnIronman() {
        game.kernel().settings().loadJson("{\"_version\":1,\"mining.gem_profit.price_source\":\"insta_sell\"}");
        valuation(Valuation.NPC);
        sack("+100 Rough Ruby Gemstone (Gemstone Sack)");
        assertEquals("insta_sell", value("price_source"));
        assertEquals(300L, value("profit"));
    }

    @Test
    void gemsWithoutAnyPriceAreUnknownAndAWarpKeepsNpcPrices() {
        valuation(Valuation.NPC);
        sack("+10 Rough Jade Gemstone (Gemstone Sack)");
        assertTrue(rows().toString().contains("price unknown"), rows().toString());
        assertFalse(rows().contains(Ui.row("Profit", Span.of("0", Tone.SUCCESS.text()), Span.of("", ThemeTokens.HUD_LABEL))));
        sack("+100 Rough Ruby Gemstone (Gemstone Sack)");
        // The warp as the server sends it: a new connection first, the profile lines later.
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location(MiningTab.CRYSTAL_HOLLOWS);
        assertEquals("npc", value("price_source"));
        assertEquals(100L, value("profit"));
        game.warp("mini2", MiningTab.CRYSTAL_HOLLOWS, "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
        assertEquals("npc", value("price_source"));
    }

    @Test
    void gemsFromAChestAreNotMined() {
        inventory();
        inventory(item("ROUGH_RUBY_GEM", "", 10, ""));
        assertEquals(10L, value("rough"));
        chat("  CHEST LOCKPICKED ");
        chat("    \uE010 Rough Ruby Gemstone x24");
        chat("    \uE053 Flawed Jade Gemstone x2");
        chat("------------");
        // One stack reaches the inventory, the other a sack. Both were given.
        inventory(item("ROUGH_RUBY_GEM", "", 34, ""));
        sack("+2 Flawed Jade Gemstone (Gemstone Sack)");
        assertEquals(10L, value("rough"));
        inventory(item("ROUGH_RUBY_GEM", "", 40, ""));
        assertEquals(16L, value("rough"));
        // The item can also come before the line that names it.
        inventory(item("ROUGH_RUBY_GEM", "", 45, ""));
        chat("  UMBER CORPSE LOOT! ");
        chat("    \uE010 Rough Ruby Gemstone x5");
        assertEquals(16L, value("rough"));
        settings.set(GemProfit.LOOT_GEMS, true);
        chat("    \uE010 Rough Ruby Gemstone x5");
        inventory(item("ROUGH_RUBY_GEM", "", 50, ""));
        assertEquals(21L, value("rough"));
    }

    @Test
    void blocksTheServerBreaksCountOnlyWhenDug() {
        String glass = "minecraft:red_stained_glass_pane";
        ServerMining.gone(game, glass, new Vec3(1, 0, 0), 0);
        sack("+8 Rough Ruby Gemstone (Gemstone Sack)");
        assertTrue(values.get(GemProfit.PER_BLOCK).isEmpty());
        ServerMining.own(game, glass, new Vec3(0, 0, 0), 0);
        ServerMining.own(game, "minecraft:stone", new Vec3(0, 1, 0), 0);
        assertEquals(8.0, value("per_block"));
    }
}
