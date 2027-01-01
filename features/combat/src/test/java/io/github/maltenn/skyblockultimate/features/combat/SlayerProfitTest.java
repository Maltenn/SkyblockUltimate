package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The slayer tracker through the real wiring: sidebar quest lines, chat, alerts, triggers and values. */
class SlayerProfitTest {
    @TempDir
    Path folder;

    private Instant now = Instant.parse("2026-12-14T12:00:00Z");
    private ReplayHarness harness;
    private Values values;

    @BeforeEach
    void start() {
        List<ModuleDescriptor> modules = new GeneratedModule().modules();
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> now, modules.toArray(ModuleDescriptor[]::new));
        harness.prices().name("SCYTHE_BLADE", "Scythe Blade").lowestBin("SCYTHE_BLADE", 18_200_000)
                .name("FOUL_FLESH", "Foul Flesh").bazaar("FOUL_FLESH", 30_000, 25_000);
        harness.prices().name("REV", "Revenant Flesh").bazaar("REV", 15, 10)
                .name("ROT", "Rotten Flesh").bazaar("ROT", 3, 2);
        tracker = harness.kernel().services().get(Trackers.class).tracker(SlayerTracker.TRACKER);
        settings = harness.kernel().services().get(Settings.class);
        values = harness.kernel().services().get(Values.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    private static Facts.Scoreboard sidebar(String... quest) {
        List<GameText> lines = Stream.concat(Stream.of("12/14/26 m1A", " Late Winter 14th", "Purse: 1,000"),
                Stream.of(quest)).map(GameText::of).toList();
        return new Facts.Scoreboard(GameText.of("SKYBLOCK"), lines);
    }

    private Tracker tracker;
    private Settings settings;
    private static final String REV = "Revenant Horror IV";
    private static final String KILL = "NICE! SLAYER BOSS SLAIN!";
    private static final String SUMMARY = "[Sacks] +52 items. (Last 30s.)";
    private static final String TOKENS = " +52 Revenant Flesh (Combat Sack)";

    @AfterEach
    void healthy() {
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    private void chat(String text, String... hover) {
        harness.accept(new Facts.Chat(GameText.of(text), false, List.of(hover)));
    }

    private void start(String boss) {
        chat("SLAYER QUEST STARTED!");
        harness.accept(sidebar("Slayer Quest", boss, "12/100 Combat XP"));
    }

    private List<Map<String, Object>> listen(String name) {
        List<Map<String, Object>> events = new ArrayList<>();
        harness.services().triggers().listen(Id.of("slayer." + name), events::add);
        return events;
    }

    @Test
    void lateLootAndSettlement() {
        var loot = listen("sack_loot");
        var quests = listen("quest_profit");
        start(REV);
        now = now.plusSeconds(30);
        chat(KILL);
        chat(KILL);
        harness.accept(sidebar());
        now = now.plusSeconds(20);
        chat(SUMMARY);
        chat(SUMMARY, TOKENS + "\n-2 Foul Flesh (Combat Sack)");
        assertEquals(520L, values.get(SlayerProfit.PROFIT_SACKS).orElseThrow());
        assertEquals(52L, values.get(SlayerProfit.PROFIT_TOKENS).orElseThrow());
        assertEquals(-49480, tracker.session("profit_revenant_4"));
        assertEquals(1, tracker.session("bosses_revenant_4"));
        assertEquals(1, loot.size());
        assertEquals(520L, loot.getFirst().get("value"));
        assertTrue(quests.isEmpty());
        now = now.plusSeconds(25);
        harness.ticks(21);
        assertEquals(-49480L, quests.getFirst().get("profit"));
        now = now.plusSeconds(120);
        chat(SUMMARY, TOKENS);
        assertEquals(1, quests.size());
        assertEquals(1, loot.size());
        tracker.resetSession();
        harness.ticks(21);
        assertEquals(0L, values.get(SlayerProfit.PROFIT_SESSION).orElseThrow());
        assertEquals(-49480L, values.get(SlayerProfit.PROFIT_TOTAL).orElseThrow());
    }

    @Test
    void filtersDuplicatesAndUnknownPrices() {
        start(REV);
        chat("VERY RARE DROP! (2x Foul Flesh)");
        chat(SUMMARY, "+2 Foul Flesh (Combat Sack)\n +3 Rotten Flesh (Combat Sack)");
        assertEquals(50000, tracker.session("profit"));
        settings.set(SlayerProfit.SACK_ITEMS, "all");
        chat(SUMMARY, " +3 Rotten Flesh (Combat Sack)");
        assertEquals(50006, tracker.session("profit"));
        start("Sven Packmaster IV");
        chat(SUMMARY, "+4 Wolf Tooth (Slayer Sack)");
        assertEquals(4, tracker.session("tokens_sven"));
        assertTrue(values.get(SlayerProfit.PROFIT_UNPRICED).orElseThrow());
        assertFalse(SlayerTracker.content(values).toString().contains("Session profit"), "not during a quest");
        values.publish(HudWidget.EXPANDED).set(true);
        assertTrue(SlayerTracker.content(values).toString().contains("~+50k"));
        chat(KILL);
        harness.kernel().events().post(new ProfileChanged(Optional.of("One"), "Two"));
        chat(SUMMARY, TOKENS);
        assertEquals(0, tracker.session("tokens_revenant"));
    }

    @Test
    void whatASackCompactsIsNoSecondDrop() {
        harness.prices().name("ROTTEN_FLESH", "Rotten Flesh").bazaar("ROTTEN_FLESH", 3, 2)
                .name("ENCHANTED_ROTTEN_FLESH", "Enchanted Rotten Flesh").bazaar("ENCHANTED_ROTTEN_FLESH", 400, 320);
        settings.set(SlayerProfit.SACK_ITEMS, "all");
        start(REV);
        chat(SUMMARY, "+200 Rotten Flesh (Combat Sack)\n+1 Enchanted Rotten Flesh (Combat Sack)", "-160 Rotten Flesh (Combat Sack)");
        assertEquals(400, tracker.session("profit_sacks"));
    }

    /** Marc's recording of 2026-12-31: 174 Viscera in one message, 173 of them crafted, added 6.3M that nobody earned. */
    @Test
    void whatThePlayerCraftsOutOfTheSacksIsNoDrop() {
        harness.prices().name("REVENANT_FLESH", "Revenant Flesh").bazaar("REVENANT_FLESH", 200, 100)
                .name("ENCHANTED_STRING", "Enchanted String").bazaar("ENCHANTED_STRING", 1_500, 1_400)
                .name("REVENANT_VISCERA", "Revenant Viscera").bazaar("REVENANT_VISCERA", 40_000, 36_650);
        settings.set(SlayerProfit.SACK_ITEMS, "all");
        long flesh = Math.round(harness.prices().worthOf("REVENANT_FLESH").orElseThrow());
        long viscera = Math.round(harness.prices().worthOf("REVENANT_VISCERA").orElseThrow());
        start(REV);
        chat(SUMMARY, "+174 Revenant Viscera (Slayer Sack)",
                "-22,076 Revenant Flesh (Slayer Sack)\n-5,536 Enchanted String (Combat Sack)");
        assertEquals(viscera + 68 * flesh, tracker.session("profit_sacks"), "one dropped, with 68 flesh");
        // More flesh dropped than one craft took.
        chat(SUMMARY, "+1 Revenant Viscera (Slayer Sack)\n+22 Revenant Flesh (Slayer Sack)",
                "-32 Enchanted String (Combat Sack)");
        assertEquals(viscera + (68 + 150) * flesh, tracker.session("profit_sacks"));
        // String taken out by hand while a Viscera drops: nothing was crafted.
        chat(SUMMARY, "+1 Revenant Viscera (Slayer Sack)", "-64 Enchanted String (Combat Sack)");
        assertEquals(2 * viscera + (68 + 150) * flesh, tracker.session("profit_sacks"));
    }

    @Test
    void theFirstProfileNameDoesNotForgetTheRunningQuest() {
        // After joining, the sidebar can show the quest before chat names the profile.
        harness.accept(sidebar("Slayer Quest", REV, "12/100 Combat XP"));
        harness.kernel().events().post(new ProfileChanged(Optional.empty(), "One"));
        harness.kernel().events().post(new PurseChanged(0, 300));
        assertEquals(300, tracker.session("profit_mob_coins"));
        chat(KILL);
        assertEquals(1, tracker.session("bosses_revenant_4"));
    }

    /** Live recordings 2026-12-14 and 2026-12-17: +5 every minute, quest or not, fight or not. */
    @Test
    void theCoinsOfATalismanAreNotSlayerProfit() {
        start(REV);
        for (int minute = 0; minute < 10; minute++) {
            now = now.plusSeconds(60);
            harness.kernel().events().post(new PurseChanged(minute * 5, minute * 5 + 5));
        }
        harness.kernel().events().post(new PurseChanged(50, 51));
        assertEquals(0, tracker.session("profit_mob_coins"));
        harness.kernel().events().post(new PurseChanged(51, 60));
        assertEquals(9, tracker.session("profit_mob_coins"));
    }

    @Test
    void purseFiltersAndGoal() {
        settings.set(SlayerProfit.GOAL, 300L);
        var goals = listen("profit_goal");
        start(REV);
        harness.kernel().events().post(new PurseChanged(50000, 2000));
        harness.kernel().events().post(new PurseChanged(0, 300));
        harness.kernel().events().post(new PurseChanged(0, 250000));
        harness.accept(new Facts.MenuOpened(1, GameText.of("Slayer"), 54));
        harness.kernel().events().post(new PurseChanged(0, 400));
        harness.accept(new Facts.MenuClosed(1));
        harness.kernel().events().post(new PurseChanged(0, 150)); // the sale reaches the sidebar late
        assertEquals(300, tracker.session("profit_mob_coins"));
        now = now.plusSeconds(3);
        chat("You collected 5,000 coins from selling Hyperion to Alex in an auction!");
        harness.kernel().events().post(new PurseChanged(0, 5100));
        assertEquals(1, goals.size());
        assertEquals(List.of("card Slayer goal reached: 300 coins", "sound LEVEL_UP"), harness.alerts());
        chat(KILL);
        assertEquals(-48000, tracker.session("profit_fees"));
        start(REV);
        harness.kernel().events().post(new PurseChanged(0, 300));
        assertEquals(400, tracker.session("profit_mob_coins"));
    }

    @Test
    void bankFailureAndShortWindow() {
        settings.set(SlayerProfit.SACK_WINDOW_SECONDS, 10L);
        start(REV);
        chat("25,000 coins were taken from your bank for Auto-Slayer.");
        chat("SLAYER QUEST FAILED!");
        assertEquals(-25000, tracker.session("profit"));
        assertTrue(values.get(SlayerProfit.PROFIT_PER_BOSS).isEmpty());
        start(REV);
        chat(KILL);
        now = now.plusSeconds(12);
        chat(SUMMARY, TOKENS);
        chat("RARE DROP! Foul Flesh");
        assertEquals(0, tracker.session("profit_sacks"));
        assertEquals(25000, tracker.session("profit_drops"));
        assertEquals(-50000, tracker.session("profit"));
    }

    @Test
    void mixedRatesAndDetails() {
        values.publish(SlayerProfit.SLASHED).set(true);
        for (int i = 0; i < 4; i++) {
            start(i == 3 ? "Sven Packmaster III" : REV);
            if (i != 3) {
                chat("VERY RARE DROP! (2x Foul Flesh)");
            }
            now = now.plusSeconds(60);
            chat(KILL);
        }
        assertEquals(-85000, tracker.session("profit_fees"));
        assertEquals(16250L, values.get(SlayerProfit.PROFIT_PER_BOSS).orElseThrow());
        assertEquals(975000L, values.get(SlayerProfit.PROFIT_PER_HOUR_FIGHT).orElseThrow());
        assertEquals("Revenant IV · 25k/boss", values.get(SlayerProfit.PROFIT_BEST_TIER).orElseThrow());
        assertTrue(values.get(SlayerProfit.PROFIT_BY_TIER).orElseThrow().startsWith("Revenant IV +75k (3)"));
        String widget = SlayerProfit.content(values).toString();
        for (String part : List.of("Slayer profit", "Sven III", "Session profit", "Profit/h in fights", "Revenant IV ×3",
                Tone.SUCCESS.text().toString(), Tone.DANGER.text().toString())) {
            assertTrue(widget.contains(part), part);
        }
        assertFalse(SlayerTracker.content(values).toString().contains("Quest cost"));
        values.publish(HudWidget.EXPANDED).set(true);
        String card = SlayerTracker.content(values).toString();
        for (String part : List.of("Drop value", "Sack value", "Quest cost", "/boss", Tone.DANGER.text().toString())) {
            assertTrue(card.contains(part), part);
        }
        assertFalse(card.contains("Mob coins"));
        settings.set(SlayerProfit.BREAKDOWN, false);
        harness.ticks(21);
        assertFalse(SlayerTracker.content(values).toString().contains("Quest cost"));
    }

    private void wear() {
        harness.session().values().publish(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.ARMOR_HELMET).set(
                io.github.maltenn.skyblockultimate.domain.item.ItemReader.read(Map.of("id",
                        io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops.HELMET), "Hat", List.of(), 1).orElseThrow());
    }

    @Test
    void theArchfiendHelmetDoublesOrDeletesADrop() {
        wear();
        start(REV);
        chat("RARE DROP! Foul Flesh");
        chat("WOMP WOMP! You just DELETED a Foul Flesh!");
        harness.ticks(10);
        assertEquals(0, tracker.session("profit_drops"));
        chat("RARE DROP! Foul Flesh");
        chat("JACKPOT! You just DOUBLED a Foul Flesh!");
        assertEquals(50000, tracker.session("profit_drops"));
    }

    @Test
    void diggingAndFarmingAreNoSlayerDrops() {
        var drops = listen("drop");
        start(REV);
        chat("RARE DROP! You dug out a Griffin Feather!");
        chat("RARE DROP! You dropped 48x Enchanted Melon Slice!");
        assertEquals(0, drops.size());
        assertEquals(Optional.of(false), values.get(SlayerProfit.PROFIT_UNPRICED));
        assertTrue(values.get(SlayerProfit.LAST_DROP).isEmpty());
    }

    private void picked(int count) {
        harness.kernel().events().post(new ItemGained("REV", "REV", "Revenant Flesh", count));
    }

    @Test
    void lootWithoutASackCountsFromTheInventory() {
        picked(9); // no quest
        start(REV);
        harness.kernel().events().post(new ItemGained("DIRT", "DIRT", "Dirt", 5));
        assertEquals(0, tracker.session("profit_drops"));
        picked(20);
        assertEquals(200, tracker.session("profit_drops"));
        assertEquals(20, tracker.session("tokens_revenant"));
        now = now.plusSeconds(20);
        chat(KILL);
        now = now.plusSeconds(2);
        picked(52);
        assertEquals(720, tracker.session("profit_drops"));
        assertEquals(720 - 50_000, tracker.session("profit_revenant_4"));
    }

    @Test
    void chatInventoryAndSackTellTheSameDropOnce() {
        start(REV);
        chat("VERY RARE DROP! (2x Foul Flesh)");
        harness.kernel().events().post(new ItemGained("FOUL_FLESH", "FOUL_FLESH", "Foul Flesh", 2));
        chat(SUMMARY, "+2 Foul Flesh (Combat Sack)");
        assertEquals(50_000, tracker.session("profit"));
        picked(30);
        chat(SUMMARY, TOKENS);
        assertEquals(50_520, tracker.session("profit"));
        assertEquals(52, tracker.session("tokens_revenant"));
    }

    @Test
    void whatCameFromASackOrTheGroundIsNoLoot() {
        start(REV);
        picked(40);
        chat(SUMMARY, " -30 Revenant Flesh (Combat Sack)");
        assertEquals(100, tracker.session("profit"));
        assertEquals(10, tracker.session("tokens_revenant"));
        chat(SUMMARY, " -30 Revenant Flesh (Combat Sack)");
        assertEquals(0, tracker.session("profit"));
        chat(SUMMARY, " -30 Revenant Flesh (Combat Sack)");
        assertEquals(0, tracker.session("profit"));

        harness.kernel().events().post(new ItemLost("REV", "REV", "Revenant Flesh", 10));
        picked(12);
        assertEquals(20, tracker.session("profit"));
        now = now.plusSeconds(16);
        picked(1);
        assertEquals(30, tracker.session("profit"));
    }

    @Test
    void inventoryLootAcrossAWarpAndIntoAnotherProfile() {
        harness.warp("mini1A", "hub", "One", "691d6a3b-23ea-4541-80b5-771facc73b11");
        start(REV);
        picked(10);
        assertEquals(100, tracker.session("profit"));
        chat(KILL);
        harness.warp("mini2A", "hub", "One", "691d6a3b-23ea-4541-80b5-771facc73b11");
        chat(SUMMARY, "+10 Revenant Flesh (Combat Sack)");
        assertEquals(100 - 50_000, tracker.session("profit"));
        harness.warp("mini3A", "hub", "Two", "691d6a3b-23ea-4541-80b5-771facc73b12");
        picked(10);
        assertEquals(0, tracker.session("tokens_revenant"));
    }

    @Test
    void whatCameWhilePausedIsNotTakenBackAfterwards() {
        start(REV);
        picked(10);
        var trackers = harness.kernel().services().get(Trackers.class);
        trackers.setPaused(true);
        picked(30);
        trackers.setPaused(false);
        chat(SUMMARY, " -5 Revenant Flesh (Combat Sack)");
        assertEquals(50, tracker.session("profit"));
        chat(SUMMARY, " -30 Revenant Flesh (Combat Sack)");
        assertEquals(0, tracker.session("profit"), "never below what was counted");
        assertEquals(0, tracker.session("tokens_revenant"));
    }
}
