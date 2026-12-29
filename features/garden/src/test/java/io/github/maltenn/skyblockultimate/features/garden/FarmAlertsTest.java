package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** Pest cooldown, milestone goal, Sowdust and the Atmospheric Filter through the real wiring. */
class FarmAlertsTest {
    private static final String ONE = "00000000-0000-0000-0000-000000000001";
    private static final String TWO = "00000000-0000-0000-0000-000000000002";
    /** From the recording of 2026-12-14, with Hypixel's stat glyphs. */
    private static final List<String> FILTER = List.of("Skilled Game Stage", "", "Accessory Power: +12", "",
            "While on your Garden, grants a buff", "depending on the SkyBlock season:", "",
            " ✧ Spring", "    Grants +25\ue051 Farming Fortune.", " ✧ Summer", "    Grants +20☯ Farming Wisdom.",
            " ✧ Autumn", "    \ue07f Pests spawn 15% more often.", " ✦ Winter", "    Earn +5% Brass from Visitors.",
            "", "a EPIC ACCESSORY a", "", "Left-click to remove!");
    private Instant now = Instant.ofEpochSecond(SkyblockCalendar.EPOCH_SECOND);
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        settings = game.kernel().settings();
        held = values.publish(SkyblockValues.HELD_ITEM);
        garden(ONE);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void garden(String profile) { game.warp("mini1", "garden", "Apple", profile); }

    private void seconds(int n) {
        for (int i = 0; i < n; i++) {
            now = now.plusSeconds(1);
            game.ticks(20);
        }
    }

    private void farm(int n) {
        for (int i = 0; i < n; i++) {
            game.kernel().events().post(new BlockBroken("minecraft:wheat", new Vec3(0, 70, 0), now.toEpochMilli()));
            seconds(1);
        }
    }

    private void pests(int alive, String cooldown) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("Info", "Area: Garden", "Pests:",
                " Alive: " + alive, " Cooldown: " + cooldown).stream().map(GameText::of).toList()));
    }

    private List<String> said(String word) {
        return game.said().stream().filter(line -> line.contains(word)).toList();
    }

    @Test void warnsOncePerSpawnWhileFarmingAndNotAfterAWarp() {
        settings.set(PestCooldown.ALERT, true);
        List<Map<String, Object>> soon = new ArrayList<>();
        game.services().triggers().listen(Id.of("garden.pest_ready_soon"), soon::add);
        pests(0, "READY");
        farm(3);
        assertEquals(List.of(), said("Pests can spawn"), "it was ready before");
        pests(1, "20s");
        seconds(15);
        assertEquals(List.of(), said("Pests can spawn"), "not farming");
        assertEquals(5L, values.get(PestCooldown.READY_IN).orElseThrow());
        farm(3);
        assertEquals(1, said("Pests can spawn in").size(), game.said().toString());
        assertEquals(1, soon.size());
        pests(1, "READY");
        farm(3);
        garden(ONE);
        pests(1, "READY");
        farm(3);
        assertEquals(1, said("Pests can spawn").size());
        pests(2, "15s");
        farm(8);
        assertEquals(2, said("Pests can spawn").size());
    }

    @Test void theAlertStartsOffButTheTimeIsThere() {
        pests(0, "12s");
        farm(6);
        assertEquals(List.of(), said("Pests can spawn"));
        assertEquals(6L, values.get(PestCooldown.READY_IN).orElseThrow());
        pests(8, "MAX PESTS");
        seconds(1);
        assertTrue(values.get(PestCooldown.READY_IN).isEmpty());
    }

    private void hoe(long count) {
        held.set(ItemReader.read(ItemReader.parseJson("{\"id\":\"THEORETICAL_HOE_WHEAT_3\",\"uuid\":\"a\","
                + "\"farmed_cultivating\":" + count + "}"), "Hoe", List.of(), 1).orElseThrow());
    }

    private long wheat(long from, int seconds, int each) {
        for (int i = 0; i < seconds; i++) {
            hoe(from += each);
            seconds(1);
        }
        return from;
    }

    private void milestone(String line) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("Info", "Area: Garden",
                "Crop Milestones:", " " + line).stream().map(GameText::of).toList()));
    }

    @Test void everyTierWarnsShortlyBeforeAndOnce() {
        settings.set(MilestoneAlert.WARN, "every");
        milestone("Wheat 10: 0%");
        hoe(1000);
        seconds(1);
        var table = MilestoneTable.CROPS.get("Wheat");
        long size = table.total(11) - table.total(10);
        int each = (int) Math.ceil(size / 60.0);
        long count = wheat(1000, 40, each);
        assertEquals(List.of(), said("Wheat 11 in"));
        count = wheat(count, 30, each);
        assertEquals(1, said("Wheat 11 in").size(), game.said().toString());
        milestone("Wheat 10: 99%");
        wheat(count, 5, 1);
        assertEquals(1, said("Wheat 11 in").size());
    }

    @Test void aGoalShowsItsWayAndIsTheOnlyWarningByDefault() {
        milestone("Wheat 10: 0%");
        var table = MilestoneTable.CROPS.get("Wheat");
        int each = (int) Math.ceil((table.total(11) - table.total(10)) / 60.0);
        hoe(1000);
        long count = wheat(1000, 20, each);
        assertTrue(values.get(MilestoneAlert.GOAL_TIER).isEmpty());
        settings.set(MilestoneAlert.GOAL, 12L);
        count = wheat(count, 45, each);
        assertEquals(12L, values.get(MilestoneAlert.GOAL_TIER).orElseThrow());
        long left = values.get(MilestoneAlert.GOAL_LEFT).orElseThrow();
        assertTrue(left > 0 && left < table.total(12) - table.total(11) + each * 5L, Long.toString(left));
        assertTrue(values.get(MilestoneAlert.GOAL_ETA).isPresent());
        assertEquals(List.of(), said("Wheat 11 in"));
        while (values.get(MilestoneAlert.GOAL_TIER).isPresent()) count = wheat(count, 1, each);
        assertEquals(1, said("Wheat 12 in").size(), game.said().toString());
    }

    private void sidebar(String line) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Copper: 4,432"), GameText.of(line))));
    }

    @Test void sowdustRateAndGoal() {
        settings.set(Sowdust.GOAL, 1_010_000L);
        sidebar("Sowdust: 1,000,000");
        hoe(1000);
        long count = wheat(1000, 2, 20);
        sidebar("Sowdust: 1,001,000");
        count = wheat(count, 40, 20);
        sidebar("Sowdust: 1,005,000");
        count = wheat(count, 1, 20);
        assertEquals(1_005_000L, values.get(Sowdust.AMOUNT).orElseThrow());
        assertEquals(439_024, values.get(Sowdust.PER_HOUR).orElseThrow(), 5_000);
        assertEquals(41, values.get(Sowdust.GOAL_ETA).orElseThrow(), 1);
        assertEquals(List.of(), said("Sowdust"));
        sidebar("Sowdust: 1,010,500");
        assertEquals(1, said("Sowdust goal reached").size());
        garden(ONE);
        sidebar("Sowdust: 1,011,000");
        seconds(2);
        assertEquals(1, said("Sowdust goal reached").size());
    }

    private void menu(String title, boolean filter, List<String> lore) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(12, "minecraft:player_head",
                filter ? "ATMOSPHERIC_FILTER" : "PRESSURE_ARTIFACT", 1, GameText.of("Thing"),
                lore.stream().map(GameText::of).toList()))));
    }

    @Test void theFilterTellsItsPerkAndTheNextSeason() {
        seconds(1);
        assertTrue(values.get(SeasonPerk.PERK).isEmpty(), "nobody asked");
        menu("Auctions Browser", true, FILTER);
        seconds(1);
        assertTrue(values.get(SeasonPerk.PERK).isEmpty(), "somebody else's");
        game.warp("mini2", "hub", "Apple", ONE);
        menu("Accessory Bag (1/2)", true, FILTER);
        assertEquals("+25 Farming Fortune", values.get(SeasonPerk.PERK).orElseThrow());
        garden(ONE);
        now = SeasonPerk.next(now).minusSeconds(2);
        seconds(1);
        assertEquals("Spring", values.get(SeasonPerk.SEASON).orElseThrow());
        assertEquals(1L, values.get(SeasonPerk.LEFT).orElseThrow());
        assertEquals(List.of(), said("Summer"));
        seconds(2);
        assertEquals("+20 Farming Wisdom", values.get(SeasonPerk.PERK).orElseThrow());
        assertEquals(1, said("Summer · +20 Farming Wisdom").size(), game.said().toString());
        now = SeasonPerk.next(now).plusSeconds(1);
        garden(ONE); // the change happened while away
        seconds(2);
        assertEquals("Pests spawn 15% more often", values.get(SeasonPerk.PERK).orElseThrow());
        assertEquals(List.of(), said("Autumn"));
        garden(TWO);
        assertTrue(values.get(SeasonPerk.PERK).isEmpty());
        garden(ONE);
        assertTrue(values.get(SeasonPerk.PERK).isPresent());
        menu("Accessory Bag (1/2)", false, List.of());
        assertTrue(values.get(SeasonPerk.PERK).isPresent(), "it can be on the other page");
        menu("Accessory Bag (2/2)", false, List.of());
        assertTrue(values.get(SeasonPerk.PERK).isEmpty(), "sold");
    }

    @Test void seasonsAndUpgradedNumbers() {
        assertEquals("+30 Farming Fortune", SeasonPerk.read(FILTER.stream()
                .map(line -> line.replace("+25", "+30")).toList()).get("Spring"));
        assertEquals(4, SeasonPerk.read(FILTER).size());
        Instant winter = SkyblockCalendar.startOf(3, new io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate(
                io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate.Season.LATE_WINTER, 31));
        assertEquals("Winter", SeasonPerk.season(winter));
        assertEquals(winter.plusSeconds(SkyblockCalendar.DAY_SECONDS), SeasonPerk.next(winter));
    }

    @Test void aCropHasAGoalOfItsOwn() {
        milestone("Wheat 10: 0%");
        hoe(1000);
        long count = wheat(1000, 5, 20);
        var commands = game.services().modCommands();
        assertEquals("Goal: Wheat 12", commands.run("cropgoal 12").text());
        assertEquals("Goal: Carrot 40", commands.run("cropgoal carrot 40").text());
        assertEquals("Wheat 12, Carrot 40", settings.get(MilestoneAlert.GOALS));
        settings.set(MilestoneAlert.GOAL, 20L);
        wheat(count, 2, 20);
        assertEquals(12L, values.get(MilestoneAlert.GOAL_TIER).orElseThrow());
        assertEquals("No goal for Wheat", commands.run("cropgoal wheat off").text());
        wheat(count, 2, 20);
        assertEquals(20L, values.get(MilestoneAlert.GOAL_TIER).orElseThrow());
        assertEquals("Carrot 40", commands.run("cropgoal").text());
        assertEquals("No crop called \"corn\"", commands.run("cropgoal corn 5").text());
        assertEquals("The last tier is 46", commands.run("cropgoal wheat 60").text());
        assertEquals(Map.of("Carrot", 40), MilestoneAlert.goals("carrot 40, corn 3, wheat, Wheat off, Wheat 99"));
    }

    @Test void thePestWarningRepeatsUntilTheWardrobeOpens() {
        settings.set(PestCooldown.ALERT, true);
        settings.set(PestCooldown.REPEAT, 5L);
        pests(1, "12s");
        farm(15);
        assertTrue(said("Pests can spawn").size() >= 3, game.said().toString());
        game.accept(new Facts.MenuOpened(1, GameText.of("Wardrobe (1/2)"), 54));
        int before = said("Pests can spawn").size();
        farm(12);
        assertEquals(before, said("Pests can spawn").size());
        pests(1, "READY");
        farm(12);
        assertEquals(before, said("Pests can spawn").size());
        pests(2, "12s");
        farm(10);
        assertTrue(said("Pests can spawn").size() > before);
        pests(3, "4m 0s");
        before = said("Pests can spawn").size();
        farm(12);
        assertEquals(before, said("Pests can spawn").size());
    }

    @Test void aCooldownThatStartsOverEndsThePestWarning() {
        settings.set(PestCooldown.ALERT, true);
        settings.set(PestCooldown.REPEAT, 5L);
        pests(1, "12s");
        farm(4);
        int before = said("Pests can spawn").size();
        assertTrue(before > 0);
        // Other gear, no new pest.
        pests(1, "3m 0s");
        farm(20);
        assertEquals(before, said("Pests can spawn").size(), game.said().toString());
    }

    @Test void timeBetweenPestsCountsOnlyWhileFarming() {
        settings.set(PestCooldown.PACE, true);
        pests(0, "READY");
        farm(5);
        pests(1, "2m 30s");
        assertEquals(150L, values.get(PestCooldown.MEASURED).orElseThrow());
        assertTrue(values.get(PestCooldown.AVERAGE).isEmpty(), "one spawn is no gap");
        farm(200);
        pests(3, "2m 0s");
        assertEquals(200L, values.get(PestCooldown.AVERAGE).orElseThrow());
        assertEquals(120L, values.get(PestCooldown.MEASURED).orElseThrow());
        farm(5);
        pests(4, "1m 55s");
        assertEquals(200L, values.get(PestCooldown.AVERAGE).orElseThrow(), "the rest of the same spawn");
        farm(10);
        seconds(300);
        farm(10);
        pests(5, "2m 0s");
        assertEquals(200L, values.get(PestCooldown.AVERAGE).orElseThrow(), "a break");
        farm(100);
        garden(ONE);
        pests(5, "READY");
        farm(3);
        pests(6, "2m 0s");
        assertEquals(200L, values.get(PestCooldown.AVERAGE).orElseThrow(), "a warp");
        farm(240);
        pests(7, "2m 0s");
        assertEquals(220L, values.get(PestCooldown.AVERAGE).orElseThrow());
        garden(TWO);
        assertTrue(values.get(PestCooldown.AVERAGE).isEmpty());
        assertTrue(values.get(PestCooldown.MEASURED).isEmpty());
        garden(ONE);
        assertEquals(120L, values.get(PestCooldown.MEASURED).orElseThrow());
    }

    @Test void pausedTrackersMeasureNoPests() {
        game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class).setPaused(true);
        pests(0, "READY");
        farm(5);
        pests(1, "2m 30s");
        farm(200);
        pests(2, "2m 30s");
        assertTrue(values.get(PestCooldown.AVERAGE).isEmpty());
    }

    private void contest(String startsIn) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("Info", "Area: Garden",
                "Jacob's Contest:", " Starts in: " + startsIn, " \u25CB Mushroom", " \u25CB Carrot", " \u25CB Pumpkin")
                .stream().map(GameText::of).toList()));
    }

    @Test void theTaskbarFlashesOncePerContestWhenAsked() {
        settings.set(ContestWatch.REMIND, true);
        contest("2m");
        assertFalse(game.alerts().contains("attention"), "off by default");
        settings.set(io.github.maltenn.skyblockultimate.api.alert.Alerts.FLASH, true);
        now = now.plusSeconds(3600);
        contest("2m");
        contest("1m");
        garden(ONE);
        contest("1m");
        assertEquals(1, game.alerts().stream().filter("attention"::equals).count(), game.alerts().toString());
    }

    /** Now and then the widget arrives without its cooldown line. Eight pests are the most there can be. */
    @Test void aFullGardenIsFullWithoutTheCooldownLine() {
        settings.set(PestCooldown.ALERT, true);
        pests(8, "2m 0s");
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("Info", "Area: Garden", "Pests:",
                " Alive: 8").stream().map(GameText::of).toList()));
        seconds(1);
        pests(7, "READY");
        farm(3);
        assertEquals(List.of(), said("Pests can spawn"), "the player made room, no clock ran out");
    }
}
