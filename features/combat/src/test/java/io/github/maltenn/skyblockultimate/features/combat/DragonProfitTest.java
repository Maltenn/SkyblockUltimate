package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.combat.DragonProfit.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DragonProfitTest {
    private static final String EYE = "☬ You placed a Summoning Eye! (1/8)";
    private static final String SPAWN = "☬ The Old Dragon has spawned!";
    private static final String DOWN = "OLD DRAGON DOWN!";
    private static final String TOP = "1st Damager - [VIP] Jarre07 - 9,659,033";
    private static final String OWN = "Your Damage: 3,198,068 (Position #3)";
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Instant now = Instant.EPOCH;
    private final List<Map<String,Object>> results = new ArrayList<>();
    private final List<Map<String,Object>> loot = new ArrayList<>();
    private final List<Map<String,Object>> profits = new ArrayList<>();

    @TempDir Path directory;

    @BeforeEach void start() {
        game = ReplayHarness.withServices(directory, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        // What a sale costs has its own test: the others count whole Bazaar prices.
        settings.set(BazaarTax.SETTING, 0L);
        off("superior_dragon");
        off("area_bosses");
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("combat_3");
        board("Dragon's Nest");
        game.services().triggers().listen(Id.of("dragon.result"), results::add);
        game.services().triggers().listen(Id.of("dragon.loot"), loot::add);
        game.services().triggers().listen(Id.of("dragon.profit"), profits::add);
        game.prices().bazaar("SUMMONING_EYE", 1400000, 1300000).bazaar("ESSENCE_DRAGON", 20, 10)
                .name("OLD_FRAGMENT", "Old Dragon Fragment").bazaar("OLD_FRAGMENT", 200, 100);
    }

    private void off(String name) {
        settings.set(Setting.toggle("combat." + name + ".enabled", true), false);
        game.kernel().features().refresh();
    }
    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }
    private void location(String mode) { game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null)); }
    private void tab() {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"), GameText.of("Dragon: (Wise)"))));
    }
    private void board(String area, String... extra) {
        var lines = new ArrayList<>(List.of(GameText.of("12/14/26 m1A"), GameText.of("⏣ " + area)));
        for (String s : extra) lines.add(GameText.of(s));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), lines));
    }
    private void chat(String... lines) {
        for (String line : lines) game.accept(new Facts.Chat(GameText.of(line), false));
    }
    private void gain(String id, int count) { game.kernel().events().post(new ItemGained(id, id, id, count)); }
    private void waitSeconds(long n) { now = now.plusSeconds(n); game.ticks(20); }
    private void sacks() {
        game.accept(new Facts.Chat(GameText.of("[Sacks] +12 items. (Last 30s.)"), false,
                List.of(" +5 Old Dragon Fragment (Small Dragon Sack)\n -2 Old Dragon Fragment (Small Dragon Sack)")));
    }

    @Test void complete() {
        game.prices().lowestBin("OLD_DRAGON_LEGGINGS", 3400000).npc("REMNANT_OF_THE_EYE", 5).npc("CRYSTAL_FRAGMENT", 20);
        chat(EYE, "☬ You placed a Summoning Eye! (2/8)", SPAWN, SPAWN);
        game.prices().bazaar("SUMMONING_EYE", 2, 1);
        gain("REMNANT_OF_THE_EYE", 2);
        gain("CRYSTAL_FRAGMENT", 1);
        gain("OLD_FRAGMENT", 20);
        board("Dragon's Nest", "Dragon HP: 14,659,354 ❤", "Your Damage: 439,753.6");
        assertEquals(439753.6, values.get(FIGHT_DAMAGE).orElseThrow());
        assertEquals(270L, values.get(FIGHT_WEIGHT_MIN).orElseThrow());
        waitSeconds(60);
        chat(DOWN, TOP, "1st Damager - Alex - 100", OWN, OWN);
        assertTrue(values.get(FIGHT_DAMAGE).isEmpty());
        assertEquals(1, results.size());
        assertEquals(433L, results.getFirst().get("weight"));
        gain("OLD_DRAGON_LEGGINGS", 1);
        gain("OLD_FRAGMENT", 3);
        sacks();
        assertTrue(profits.isEmpty());
        waitSeconds(45);
        assertEquals(6, loot.size(), loot.toString());
        assertEquals("sack", loot.get(4).get("source"));
        assertEquals(1, profits.size());
        assertEquals(false, profits.getFirst().get("partial"));
        assertEquals(2600000L, values.get(LAST_EYE_COST).orElseThrow());
        assertEquals(732880L, values.get(PROFIT_TOTAL).orElseThrow());
        assertEquals(43972800L, values.get(PROFIT_PER_HOUR).orElseThrow());
        assertEquals(433L, values.get(LAST_WEIGHT).orElseThrow());
        assertEquals(1, game.hovers().size(), game.alerts().toString());
        String hover = game.hovers().getFirst();
        for (String part : List.of("Base 200", "Share 33", "Measured 8", "~Dragon Essence", "Leggings 360"))
            assertTrue(hover.contains(part), hover);
        assertTrue(values.get(RECENT).isPresent());
        waitSeconds(20);
        assertTrue(values.get(CARD).isEmpty());
    }

    /** Two found eyes (1.3M each) and leggings for 2.65M: 50,000 of profit before fees, 29,500 after them. */
    @Test void aSaleCostsFees() {
        settings.set(BazaarTax.SETTING, 125L);
        settings.set(ESSENCE, false);
        game.prices().lowestBin("OLD_DRAGON_LEGGINGS", 2_650_000);
        chat(EYE, "☬ You placed a Summoning Eye! (2/8)", SPAWN, DOWN, TOP, OWN);
        gain("OLD_DRAGON_LEGGINGS", 1);
        waitSeconds(46);
        assertEquals(2_567_500L, values.get(LAST_EYE_COST).orElseThrow());
        assertEquals(2_597_000L, values.get(LAST_LOOT).orElseThrow());
        assertEquals(29_500L, values.get(LAST_PROFIT).orElseThrow());
        settings.set(EYE_COST, "buy");
        chat(EYE, SPAWN);
        assertEquals(1_400_000L, values.get(FIGHT_EYE_COST).orElseThrow(), "a bought eye costs its whole price");
    }

    @Test void recoveredBuyAndMissingSummary() {
        settings.set(EYE_COST, "buy");
        chat(EYE, "☬ You placed a Summoning Eye! (2/8)", "You recovered a Summoning Eye!", SPAWN);
        assertEquals(1400000L, values.get(FIGHT_EYE_COST).orElseThrow());
        chat(DOWN);
        waitSeconds(11);
        chat(TOP, OWN);
        gain("DRAGON_CLAW", 1);
        chat(EYE);
        assertTrue(results.isEmpty());
        assertEquals(true, profits.getFirst().get("partial"));
        assertTrue(values.get(LAST_WEIGHT).isEmpty());
        assertTrue(game.alerts().getLast().contains("no price"));
        assertTrue(game.alerts().getLast().contains("110+"));
    }

    @Test void protectorAndSpectator() {
        chat("☬ Steve placed a Summoning Eye! (1/8)", SPAWN, OWN);
        board("Dragon's Nest", "Protector HP: 4,600,000 ❤", "Your Damage: 439,753.6");
        assertTrue(values.get(CARD).isEmpty());
        chat(DOWN, "Party > Alice: Your Damage: 5 (Position #1)", "ENDSTONE PROTECTOR DOWN!", TOP, OWN);
        waitSeconds(60);
        assertTrue(results.isEmpty());
        assertTrue(profits.isEmpty());
    }

    @Test void lateTabAndReset() {
        chat(SPAWN);
        location("hub");
        location("combat_3");
        tab();
        assertTrue(values.get(CARD).isEmpty());
        chat("WISE DRAGON DOWN!");
        waitSeconds(46);
        assertTrue(profits.isEmpty());
        assertTrue(game.hovers().isEmpty());
        location("hub");
        location("combat_3");
        tab();
        chat("WISE DRAGON DOWN!", "Your Damage: 3,198,068 (NEW RECORD!) (Position #1)");
        assertEquals(true, results.getFirst().get("late"));
        assertEquals(400L, results.getFirst().get("weight"));
        location("hub");
        assertEquals(true, profits.getFirst().get("partial"));
        assertEquals(0L, profits.getFirst().get("eye_cost"));
        location("combat_3");
        tab();
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(game.hovers().isEmpty());
    }

    @Test void areaAndZealots() {
        settings.set(ESSENCE, false);
        chat(SPAWN, DOWN, TOP, OWN);
        gain("ENDER_STONE", 1);
        gain("SUMMONING_EYE", 1);
        zealot();
        game.ticks(20);
        gain("ENDER_PEARL", 2);
        gain("ENCHANTED_ENDER_PEARL", 1);
        board("The End");
        gain("OLD_FRAGMENT", 1);
        sacks();
        waitSeconds(46);
        assertEquals(1, loot.size(), loot.toString());
        assertEquals(true, profits.getFirst().get("partial"));
        assertEquals(500L, values.get(LAST_PROFIT).orElseThrow());
    }

    @Test void profileSurvivesRestartButSessionDoesNot() {
        String profile = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
        chat(profile, EYE, SPAWN, DOWN, TOP, OWN);
        gain("OLD_FRAGMENT", 2);
        waitSeconds(46);
        game.services().flush();
        assertEquals(-1299750L, values.get(PROFIT_SESSION).orElseThrow());
        healthy();
        start();
        assertTrue(values.get(LAST_KIND).isEmpty());
        chat(profile);
        assertEquals("Old", values.get(LAST_KIND).orElseThrow());
        assertEquals(-1299750L, values.get(PROFIT_TOTAL).orElseThrow());
        assertEquals(333L, values.get(BEST_WEIGHT).orElseThrow());
        assertTrue(values.get(PROFIT_SESSION).isEmpty());
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test void shortWindowPetAndNoEyeExclusion() {
        settings.set(COUNT_NO_EYES, false);
        settings.set(CHAT, false);
        game.prices().lowestBin("ENDER_DRAGON;4", 100000000);
        chat("☬ The Superior Dragon has spawned!", "SUPERIOR DRAGON DOWN!", TOP, OWN);
        game.kernel().events().post(new ItemGained("PET", "ENDER_DRAGON;4", "Ender Dragon", 1));
        waitSeconds(16);
        settings.set(LOOT_SECONDS, 15L);
        assertEquals(97000100L, values.get(LAST_PROFIT).orElseThrow());
        assertEquals(1L, values.get(PROFIT_FIGHTS).orElseThrow());
        assertTrue(values.get(PROFIT_TOTAL).isEmpty());
        assertEquals(10L, loot.getLast().get("count"));
        assertTrue(game.hovers().isEmpty());
    }

    @Test void nextSpawnAndProtectorCloseOnce() {
        chat(EYE, SPAWN, DOWN, TOP, OWN, SPAWN);
        assertEquals(1, profits.size());
        assertTrue(values.get(CARD).isEmpty());
        chat(DOWN, TOP, OWN, "ENDSTONE PROTECTOR DOWN!", TOP, OWN);
        waitSeconds(60);
        assertEquals(2, profits.size());
        assertEquals(2, results.size());
        assertEquals(1L, values.get(PROFIT_EYES).orElseThrow());
    }

    @Test void npcAndDisable() {
        game.prices().valuation(Valuation.NPC).npc("OLD_FRAGMENT", 3).npc("SUMMONING_EYE", 10);
        settings.set(ESSENCE, false);
        chat(EYE, SPAWN, DOWN, TOP, OWN);
        gain("OLD_FRAGMENT", 2);
        assertTrue(values.get(CARD).isPresent());
        settings.set(CARD_ON, false);
        assertTrue(values.get(CARD).isEmpty());
        off("dragon_profit");
        assertEquals(-4L, profits.getFirst().get("profit"));
        assertEquals(true, profits.getFirst().get("partial"));
        assertTrue(values.get(LAST_PROFIT).isEmpty());
        assertTrue(values.get(PROFIT_TOTAL).isEmpty());
        chat(EYE, SPAWN);
        assertTrue(values.get(FIGHT_EYE_COST).isEmpty());
    }

    private void fight(String... damagers) {
        var lines = new ArrayList<>(List.of(GameText.of("Info"), GameText.of("Dragon: (Old)")));
        for (String line : damagers) lines.add(GameText.of(line));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines));
    }

    @Test void theOwnRoundedRowIsNobodyElse() {
        chat(EYE, SPAWN);
        fight(" Me: 7.4M❤", " Other: 3M❤", " Third: 457k❤");
        board("Dragon's Nest", "Dragon HP: 14,659,354 ❤", "Your Damage: 7,351,234.6");
        assertEquals(1L, values.get(FIGHT_PLACE).orElseThrow());
        assertEquals(DragonWeight.of(1, 1, 7_351_234.6, 7_351_234.6).total(), values.get(FIGHT_WEIGHT).orElseThrow());
        board("Dragon's Nest", "Dragon HP: 14,659,354 ❤", "Your Damage: 7,351,235");
        fight(" Other: 7.6M❤", " Me: 7.4M❤", " Third: 457k❤");
        assertEquals(2L, values.get(FIGHT_PLACE).orElseThrow());
    }

    @Test void theDamageListGivesThePlaceDuringTheFight() {
        chat(EYE, SPAWN);
        fight(" JamBeastie: 7.4M❤", " Other: 3M❤", " Third: 457k❤");
        assertTrue(values.get(FIGHT_PLACE).isEmpty(), "No own damage yet");
        board("Dragon's Nest", "Dragon HP: 14,659,354 ❤", "Your Damage: 100,000");
        assertTrue(values.get(FIGHT_PLACE).isEmpty(), "Fourth or worse");
        assertTrue(values.get(CARD).orElseThrow().toString().contains("~#4+"));
        assertEquals(DragonWeight.of(100, 1, 100_000, 7.4e6).total(), values.get(FIGHT_WEIGHT).orElseThrow());
        board("Dragon's Nest", "Dragon HP: 9,659,354 ❤", "Your Damage: 5,000,000");
        assertEquals(2L, values.get(FIGHT_PLACE).orElseThrow());
        assertEquals(DragonWeight.of(2, 1, 5e6, 7.4e6).total(), values.get(FIGHT_WEIGHT).orElseThrow());
        fight(" JamBeastie: 9.4M❤", " Other: 8M❤", " Me: 5M❤");
        assertEquals(3L, values.get(FIGHT_PLACE).orElseThrow());
        chat(DOWN);
        assertTrue(values.get(FIGHT_PLACE).isEmpty() && values.get(FIGHT_WEIGHT).isEmpty());
    }

    private void usualPlaces(int... places) {
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("dragon_profit"));
        var rows = new ArrayList<String>();
        for (int place : places) rows.add(new DragonLedger.Result(DragonKind.OLD, place, 10, 270, 0, 0, 0, false, false, false).encode());
        tracker.setLabel("recent", String.join(";", rows));
    }

    @Test void theAltarSaysHowManyEyesAreEnough() {
        usualPlaces(2, 0, 1, 5, 2);
        chat("☬ Jarre07 placed a Summoning Eye! (1/8)");
        game.ticks(10);
        assertTrue(values.get(CARD).isEmpty(), "somebody else's dragon, and no eye to place");
        game.kernel().events().post(new InventorySnapshot(Map.of(0, NpcAskBookTest.stack("SUMMONING_EYE", "Summoning Eye", 1))));
        game.ticks(10);
        String card = values.get(CARD).orElseThrow().toString();
        for (String part : List.of("Altar 1/8", "Usually ~#2", "~2 eyes", "~3 eyes")) assertTrue(card.contains(part), card);
        assertFalse(card.contains("You placed"));
        chat("☬ You placed a Summoning Eye! (2/8)");
        game.ticks(10);
        assertTrue(values.get(CARD).orElseThrow().toString().contains("You placed"));
        board("The End");
        game.ticks(10);
        assertTrue(values.get(CARD).isEmpty(), "away from the altar");
        board("Dragon's Nest");
        chat(SPAWN);
        assertTrue(values.get(CARD).orElseThrow().toString().contains("Old Dragon"));
    }

    @Test void theAltarStaysQuietWithoutAKnownPlace() {
        usualPlaces(2, 0, 2);
        chat(EYE);
        game.ticks(10);
        assertTrue(values.get(CARD).isEmpty());
    }

    private void area(String... lines) {
        var entries = new ArrayList<>(List.of(GameText.of("Info"), GameText.of("Area: The End")));
        for (String line : lines) entries.add(GameText.of(line));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries));
    }

    /** Live the dragon and the eyes stand under the Area line (recording 2026-12-17). */
    @Test void linesUnderTheArea() {
        chat(EYE, "☬ You placed a Summoning Eye! (2/8)");
        area(" Eyes placed: 1/8"); // the tab list is a moment behind chat
        area(" Dragon: (Old)");
        assertEquals(2600000L, values.get(FIGHT_EYE_COST).orElseThrow());
        assertTrue(values.get(CARD).isPresent());
    }

    private void zealot() {
        game.kernel().events().post(new KillCredited(
                new MobDied(7, "Zealot", OptionalLong.empty(), List.of(), true), KillCredited.Proof.HIT));
    }

    @Test void zealotPearlsAreNoDragonLootWithTheZealotCardOff() {
        off("zealots");
        areaAndZealots();
    }
}
