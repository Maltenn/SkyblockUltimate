package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ClassMilestone.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ClassMilestoneTest {
    private static final String ENTRY = "[BOSS] The Professor: I was burdened with terrible news recently...";
    private static final String END = " ☠ Defeated The Professor in 03m 12s (NEW RECORD!)";
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now;

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.class_milestone"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only).showNotices();
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
        side("F7");
    }

    @AfterEach
    void clean() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void side(String floor) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("The Catacombs (" + floor + ")"), GameText.of("Time Elapsed: 1m"))));
    }

    private void reach(String glyph) {
        game.accept(chat("Mage Milestone " + glyph + ": You have dealt 300,000 Total Damage so far! 1h 02m 07s"));
    }

    private List<Map<String, Object>> listen(String name) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("dungeon.milestone_" + name), events::add);
        return events;
    }

    private Long number(String key) {
        return values.get(ValueKey.of("dungeon." + key, Long.class)).orElse(null);
    }

    @Test
    void startAndMissedFirst() {
        var reached = listen("reached");
        assertEquals(0L, values.get(STEP).orElseThrow());
        assertTrue(values.get(CARD).isEmpty());
        assertNull(number("milestone_next"));
        assertNull(number("milestone_amount"));
        reach("❷");
        assertEquals(2L, values.get(STEP).orElseThrow());
        assertEquals("mage", values.get(ValueKey.of("dungeon.milestone_class", String.class)).orElseThrow());
        assertEquals(300000L, number("milestone_amount"));
        assertEquals(15000000L, number("milestone_next"));
        assertEquals(List.of(Map.of("step", 2L, "class", "mage", "amount", 300000L,
                "seconds", 3727L, "counted", false)), reached);
        assertEquals(MilestoneCard.preview().next(), values.get(CARD).orElseThrow().next());
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        settings.set(HUD, true);
        reach("\uE055");
        assertEquals("~❸", values.get(CARD).orElseThrow().glyph());
    }

    @Test
    void bossOnce() {
        side("F3");
        var warnings = listen("short");
        settings.set(SOUND, true);
        reach("❶");
        assertTrue(values.get(LINE).isEmpty());
        game.accept(chat(ENTRY));
        game.accept(chat(ENTRY));
        assertEquals("Milestone ❶: no chest yet · ❷ at 750k", values.get(LINE).orElseThrow());
        assertEquals(1, warnings.size());
        assertEquals(750000L, warnings.getFirst().get("target"));
        assertEquals(List.of("sound PING"), game.alerts());
    }

    @Test
    void theTabListKnowsTheStepAfterTheGameWasClosed() {
        var warnings = listen("short");
        var reached = listen("reached");
        game.accept(DungeonsTest.tab("10", 2, 0, 0, " Your Milestone: ☠❺"));
        game.ticks(10);
        assertEquals(5L, values.get(STEP).orElseThrow());
        assertTrue(values.get(CARD).isEmpty(), "nothing was reached just now");
        game.accept(chat(ENTRY));
        assertTrue(values.get(LINE).isEmpty(), "no word about a missing chest");
        assertEquals(List.of(), warnings);
        assertEquals(List.of(), reached);
        // The tab list is a moment behind chat.
        reach("❻");
        game.accept(DungeonsTest.tab("11", 2, 0, 0, " Your Milestone: ☠❺"));
        game.ticks(10);
        assertEquals(6L, values.get(STEP).orElseThrow());
    }

    @Test
    void xpWarning() {
        side("F3");
        settings.set(SOUND, true);
        reach("②");
        game.accept(chat(ENTRY));
        assertEquals("Milestone ❷: ❸ for full XP · 3M", values.get(LINE).orElseThrow());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void quietSuccess() {
        var warnings = listen("short");
        reach("❸");
        game.accept(chat(ENTRY));
        assertTrue(warnings.isEmpty());
        assertTrue(values.get(LINE).isEmpty());
        assertTrue(values.get(CARD).orElseThrow().success());
        now = 5000;
        game.ticks(10);
        reach("❸");
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(DETAIL).isPresent());
        settings.set(SHOW_AFTER, "nine");
        reach("4");
        assertNull(values.get(CARD).orElseThrow().next());
        reach("❾");
        assertTrue(values.get(CARD).orElseThrow().success());
        now += 5000;
        game.ticks(10);
        assertTrue(values.get(CARD).isEmpty());
        side("F2");
        settings.set(SHOW_AFTER, "never");
        reach("❸");
        assertTrue(values.get(CARD).isEmpty());
    }

    private void team() {
        game.accept(DungeonsTest.tab("10", 2, 0, 0, " Your Milestone: ?", " Team Healing Done: 12.5k ",
                " Team Damage Dealt: 10,800,000❤"));
        game.ticks(10);
    }

    @Test
    void shareAndSummary() {
        var summary = listen("summary");
        settings.set(SUMMARY_LINE, true);
        reach("❸");
        team();
        assertEquals(10800000L, number("team_damage"));
        assertEquals(12500L, number("team_healing"));
        game.accept(chat(END));
        game.accept(chat("   Total Damage as Mage: 4,100,000 (NEW RECORD!)"));
        game.accept(chat("Ally Healing: 1,234"));
        assertEquals(4100000L, number("my_damage"));
        assertEquals(1234L, number("my_healing"));
        assertEquals(38L, number("my_share"));
        assertEquals(1, summary.size());
        assertEquals(38L, summary.getFirst().get("share"));
        assertEquals(1, game.alerts().size());
        assertTrue(game.alerts().getFirst().contains("Milestone ❸ · Mage · 4.1M damage · 38% of team"));
    }

    @Test
    void healing() {
        game.accept(chat(MilestonePatterns.LINE.examples().getLast()));
        team();
        game.accept(chat("Ally Healing: 6,250"));
        game.accept(chat("Total Damage as Healer: 100"));
        assertEquals(50L, number("my_share"));
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void noneAndTimeout() {
        var summary = listen("summary");
        game.accept(chat("+0 Experience (No Class Milestone Reached)"));
        assertEquals(false, summary.getFirst().get("reached"));
        side("M7");
        game.accept(chat(END));
        now = 9999;
        game.ticks(10);
        assertEquals(1, summary.size());
        now++;
        game.ticks(10);
        assertEquals(2, summary.size());
        game.accept(chat("Total Damage as Mage: 100"));
        assertNull(number("my_share"));
        assertEquals(2, summary.size());
    }

    @Test
    void runBoundaries() {
        reach("2");
        side("E");
        reach("2");
        game.accept(chat(ENTRY));
        assertTrue(values.get(STEP).isEmpty());
        assertTrue(values.get(CARD).isEmpty());
        side("M2");
        settings.set(BOSS_WARN, false);
        game.accept(chat(ENTRY));
        assertEquals("0", values.get(CARD).orElseThrow().glyph());
        assertTrue(values.get(LINE).isEmpty());
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "dynamic", null));
        side("F7");
        reach("❷");
        assertTrue(values.get(STEP).isEmpty());
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test
    void serverAndSwitch() {
        var sample = new Facts.Network(0, 1000, null, null, null, null, null, null, null, List.of(), null, 0);
        game.accept(sample);
        reach("1");
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "dungeon", null));
        game.accept(sample);
        assertTrue(values.get(CARD).isEmpty());
        side("F3");
        reach("1");
        assertTrue(values.get(CARD).isPresent());
        settings.set(Setting.toggle("dungeons.class_milestone.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(STEP).isEmpty());
        assertTrue(values.get(CARD).isEmpty());
        assertNull(number("milestone_amount"));
    }

    @Test
    void previousFloorCannotSupplyDenominator() {
        team();
        side("F1");
        game.ticks(10);
        game.accept(chat("Total Damage as Mage: 100"));
        assertNull(number("team_damage"));
        assertNull(number("my_share"));
    }
}
