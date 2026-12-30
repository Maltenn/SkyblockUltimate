package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.tab;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.dungeons.BonusEvents.BonusEvent;
import io.github.maltenn.skyblockultimate.features.dungeons.BonusEvents.Source;
import io.github.maltenn.skyblockultimate.testkit.NoWarpAfter;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DungeonBonusTest {
    private ReplayHarness game;
    private List<String> lines;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        lines = Lines.of(game);
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
    }

    private void sidebar(String floor, int seconds, int cleared) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (" + floor + ")"), GameText.of("Time Elapsed: " + seconds + "s"),
                GameText.of("Cleared: " + cleared + "%"))));
    }

    private List<Map<String, Object>> listen(String id) {
        List<Map<String, Object>> reports = new ArrayList<>();
        game.services().triggers().listen(Id.of(id), reports::add);
        return reports;
    }

    @Test
    void serverReportsEachAddOneOnce() {
        var prince = listen("dungeon.prince_killed");
        var bat = listen("dungeon.bat_killed");
        sidebar("F3", 10, 50);
        game.ticks(10);
        long base = values.get(DungeonRun.SCORE).orElseThrow();
        game.accept(chat("A Prince falls. +1 Bonus Score"));
        game.accept(chat("A Prince falls. +1 Bonus Score"));
        game.ticks(10);
        assertEquals(base + 1, values.get(DungeonRun.SCORE).orElseThrow());
        game.accept(chat("A Bat has been slain. +1 Bonus Score"));
        game.accept(chat("Party > Someone: Bat dead!"));
        game.ticks(10);
        assertTrue(values.get(DungeonSpecial.PRINCE_KILLED).orElseThrow());
        assertTrue(values.get(DungeonSpecial.BAT_KILLED).orElseThrow());
        assertEquals(base + 2, values.get(DungeonRun.SCORE).orElseThrow());
        assertEquals(List.of(Map.of("source", "hypixel", "player", "")), prince);
        assertEquals(prince, bat);
        assertEquals(List.of("Prince killed · +1 score", "Bat killed · +1 score"), lines);
    }

    @Test
    void everyTeammatesBatCountsButAnEchoDoesNot() {
        BonusEvents events = new BonusEvents(new RunClock());
        events.update(List.of("The Catacombs (F7)", "Time Elapsed: 1s"));
        events.report(BonusEvent.BAT, Source.HYPIXEL);
        events.bat(Source.HYPIXEL, "");
        events.bat(Source.PARTY, "Me");
        assertEquals(1, events.points("Me"));
        assertEquals(1, events.points(""), "the call may be ours");
        events.bat(Source.PARTY, "Alex");
        events.bat(Source.PARTY, "Alex");
        assertEquals(2, events.points("Me"));
        assertEquals(2, events.points(""));
        for (String name : List.of("A", "B", "C", "D")) events.bat(Source.PARTY, name);
        assertEquals(5, events.points("Me"));
    }

    @Test
    void onlyExactPartyReportsDuringEligibleRuns() {
        var reports = listen("dungeon.mimic_killed");
        String line = "Party > [MVP+] Alex: Mimic dead!";
        game.accept(chat(line));
        sidebar("F7", 0, 0);
        game.accept(chat(line));
        sidebar("F3", 1, 0);
        game.accept(chat(line));
        assertTrue(values.get(DungeonSpecial.MIMIC_STATE).isEmpty());
        sidebar("F7", 1, 0);
        for (String bad : List.of("Guild > Alex: Mimic dead!", "Alex: Mimic dead!", "From Alex: Mimic dead!",
                "Party > Alex: Mimic dead! jk", "Party > Alex: is Mimic dead!")) {
            game.accept(chat(bad));
        }
        assertTrue(reports.isEmpty());
        game.accept(chat(line));
        game.accept(chat("Mimic Killed!"));
        assertEquals(List.of(Map.of("source", "party", "player", "Alex")), reports);
        assertEquals(2L, values.get(DungeonSpecial.BONUS_POINTS).orElseThrow());
        assertEquals(List.of("Mimic killed"), lines);
    }

    @Test
    void evidenceOnlyGetsStronger() {
        BonusEvents events = new BonusEvents(new RunClock());
        events.update(List.of("The Catacombs (F7)", "Time Elapsed: 1s"));
        assertTrue(events.report(BonusEvent.MIMIC, Source.PARTY));
        assertFalse(events.report(BonusEvent.MIMIC, Source.SEEN));
        assertEquals(Source.SEEN, events.source(BonusEvent.MIMIC));
        assertFalse(events.report(BonusEvent.MIMIC, Source.HYPIXEL));
        assertFalse(events.report(BonusEvent.MIMIC, Source.PARTY));
        assertEquals(Source.HYPIXEL, events.source(BonusEvent.MIMIC));
    }

    @Test
    @NoWarpAfter("the tab list still shows the run before")
    void fullSecretsAreOnlyAGuessAndDoNotCarryIntoNextRun() {
        var reports = listen("dungeon.mimic_killed");
        sidebar("F6", 40, 10);
        game.accept(tab("100", 50, 0, 0));
        game.ticks(10);
        assertEquals("guess", values.get(DungeonSpecial.MIMIC_STATE).orElseThrow());
        assertEquals(2L, values.get(DungeonSpecial.BONUS_POINTS).orElseThrow());
        game.accept(chat("Mimic Killed!"));
        assertEquals("killed", values.get(DungeonSpecial.MIMIC_STATE).orElseThrow());
        assertEquals(List.of(Map.of("source", "inferred", "player", "")), reports);
        assertEquals(List.of(), lines, "a guess is no news");
        game.accept(chat("Party > Alex: BAT KILLED"));
        game.accept(chat("Party > Alex: prince dead"));
        assertEquals(4L, values.get(DungeonSpecial.BONUS_POINTS).orElseThrow());
        sidebar("F6", 1, 0);
        game.ticks(10);
        assertEquals("open", values.get(DungeonSpecial.MIMIC_STATE).orElseThrow());
        assertFalse(values.get(DungeonSpecial.PRINCE_KILLED).orElseThrow());
        assertFalse(values.get(DungeonSpecial.BAT_KILLED).orElseThrow());
        assertEquals(0L, values.get(DungeonSpecial.BONUS_POINTS).orElseThrow());
    }

    @Test
    void seenUsesExactNameAndReleasesMobDemand() {
        var reports = listen("dungeon.mimic_killed");
        sidebar("M7", 6, 20);
        assertTrue(game.session().mobs().wanted());
        game.kernel().events().post(new MobDied(1, "Zombie", OptionalLong.empty(), List.of(), false));
        assertTrue(reports.isEmpty());
        game.kernel().events().post(new MobDied(2, "Mimic", OptionalLong.empty(), List.of(), false));
        game.accept(chat("Party > Alex: Mimic dead!"));
        assertEquals(List.of(Map.of("source", "seen", "player", "")), reports);
        assertEquals(List.of("Mimic killed: tell your party"), lines);
        sidebar("M5", 7, 1);
        assertFalse(game.session().mobs().wanted());
        sidebar("M6", 8, 1);
        game.accept(new Facts.Location("hub", "SKYBLOCK", null, "hub", null));
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(DungeonSpecial.BONUS_POINTS).isEmpty());
    }

    private void bodies(double height, String armor, boolean dead) {
        var rows = new ArrayList<Facts.SeenEntity>();
        rows.add(dead ? new Facts.SeenEntity(9, Facts.SeenEntity.DEAD, null, 2, 64, 0, 0, 0, "minecraft:zombie", 40L)
                : new Facts.SeenEntity(9, Facts.SeenEntity.BODY, "minecraft:zombie", 2, 64, 0, .3, height));
        if (!dead) rows.add(new Facts.SeenEntity(9, "armor", "minecraft:zombie", 2, 64, 0, 0, 0, armor, null));
        game.accept(new Facts.Entities("Alex", 0, 64, 0, rows));
    }

    @Test
    void aSmallZombieWithoutArmourIsTheMimic() {
        var reports = listen("dungeon.mimic_killed");
        sidebar("F7", 30, 40);
        bodies(1.95, ",,,", false);
        bodies(1.95, ",,,", true);
        assertTrue(reports.isEmpty(), "a grown zombie");
        bodies(.98, ",minecraft:iron_chestplate,,", false);
        bodies(.98, "", true);
        assertTrue(reports.isEmpty(), "armour");
        bodies(.98, ",,,", false);
        assertTrue(reports.isEmpty());
        bodies(.98, ",,,", true);
        assertEquals(List.of(Map.of("source", "seen", "player", "")), reports);
        assertEquals("killed", values.get(DungeonSpecial.MIMIC_STATE).orElseThrow());
        assertEquals(2L, values.get(DungeonSpecial.BONUS_POINTS).orElseThrow());
        assertEquals(List.of("Mimic killed: tell your party"), lines);
    }

    @Test
    void hintFiresOncePerRunAndRespectsSettings() {
        var reports = listen("dungeon.mimic_missing");
        sidebar("F7", 20, 79);
        game.ticks(10);
        assertTrue(reports.isEmpty());
        sidebar("F7", 21, 80);
        game.ticks(25);
        assertEquals(List.of(Map.of("seconds", 21L)), reports);
        assertTrue(values.get(DungeonSpecial.MISSING).orElseThrow());
        Settings settings = game.kernel().services().get(Settings.class);
        settings.set(DungeonSpecial.MIMIC_HINT, false);
        settings.set(DungeonSpecial.HINT_CLEARED, 50L);
        sidebar("F7", 12, 50);
        game.ticks(10);
        assertEquals(2, reports.size());
        assertEquals(List.of("Mimic not found yet"), lines);
        game.accept(chat("Mimic Killed!"));
        assertFalse(values.get(DungeonSpecial.MISSING).orElseThrow());
    }

    @Test
    void paulsPerkCountsTenPoints() {
        sidebar("F3", 10, 50);
        game.ticks(10);
        long base = values.get(DungeonRun.SCORE).orElseThrow();
        var perk = new Election.Perk("EZPZ", "");
        game.election(Optional.of(term("Paul", List.of(perk), Optional.empty())));
        game.ticks(10);
        assertEquals(base + 10, values.get(DungeonRun.SCORE).orElseThrow());
        game.election(Optional.of(term("Paul", List.of(new Election.Perk("Marauder", "")), Optional.empty())));
        game.ticks(10);
        assertEquals(base, values.get(DungeonRun.SCORE).orElseThrow(), "Paul without the perk");
        game.election(Optional.of(term("Cole", List.of(), Optional.of(new Election.Minister("Paul", perk)))));
        game.ticks(10);
        assertEquals(base + 10, values.get(DungeonRun.SCORE).orElseThrow(), "as minister");
        game.election(Optional.empty());
        game.ticks(10);
        assertEquals(base, values.get(DungeonRun.SCORE).orElseThrow());
        try (var borrowed = values.publish(ValueKey.of("mayor.perk.ezpz.active", Boolean.class))) {
            borrowed.set(true);
            game.ticks(10);
            assertEquals(base + 10, values.get(DungeonRun.SCORE).orElseThrow(), "borrowed by Jerry");
        }
    }

    private static Election.Snapshot term(String name, List<Election.Perk> perks, Optional<Election.Minister> minister) {
        return new Election.Snapshot(name, name, perks, minister, 400, Instant.EPOCH, List.of(), false);
    }

    @Test
    void partyCallsThatSaySlainCount() {
        sidebar("F7", 10, 50);
        game.accept(chat("Party > [MVP+] Alex: mimic slain"));
        game.accept(chat("Party > Alex: Prince slain"));
        game.accept(chat("Party > Alex: bat slain"));
        assertEquals(4L, values.get(DungeonSpecial.BONUS_POINTS).orElseThrow());
    }

    private int chest(Facts.SeenEntity... extra) {
        var rows = new java.util.ArrayList<>(List.of(extra));
        rows.add(new Facts.SeenEntity(0, Facts.SeenEntity.BLOCK, "minecraft:trapped_chest", 5, 64, 5, 0, 0, null, null, null, null));
        game.accept(new Facts.Entities("Alex", 0, 64, 0, rows));
        return game.services().worldShapes().shapes().size();
    }

    @Test
    void theMimicsChestIsMarkedUntilItIsDead() {
        sidebar("F5", 30, 40);
        assertEquals(0, chest(), "no Mimic on this floor");
        sidebar("F7", 5, 0);
        assertEquals(2, chest());
        game.accept(chat("Party > Alex: Mimic dead!"));
        assertEquals(0, chest());
    }
}
