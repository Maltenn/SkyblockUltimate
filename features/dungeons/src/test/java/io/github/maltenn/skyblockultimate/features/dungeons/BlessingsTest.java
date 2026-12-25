package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.Blessings.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class BlessingsTest {
    private ReplayHarness harness;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> gains = new ArrayList<>();
    private Instant now = Instant.EPOCH;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = harness.kernel().services().get(Values.class);
        settings = harness.kernel().services().get(Settings.class);
        harness.services().triggers().listen(Id.of("dungeon.blessing_gained"), gains::add);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        location("m77CK", "dungeon");
    }

    @AfterEach
    void quiet() {
        assertEquals(List.of(), harness.errors());
        assertEquals(List.of(), harness.alerts());
    }

    private void location(String server, String island) {
        harness.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
    }

    private void sidebar(String server, String elapsed) {
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("12/14/26 " + server), GameText.of("⏣ The Catacombs (F7)"), GameText.of("Time Elapsed: " + elapsed))));
    }

    private void tab(String lines) {
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.of("Dungeon Buffs\n" + lines), List.of(GameText.of("Dungeon Info"))));
        harness.ticks(10);
    }

    private void empty() {
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(SUMMARY).isEmpty());
        assertTrue(values.get(ESTIMATE).isEmpty());
        assertTrue(values.get(Id.of("dungeon.blessing_power")).isEmpty());
    }

    @Test
    void chatThenConfirmationAndBoss() {
        empty();
        tab("Blessing of Power V");
        assertEquals(5L, values.get(Id.of("dungeon.blessing_power")).orElseThrow());
        assertEquals(0L, values.get(Id.of("dungeon.blessing_time")).orElseThrow());
        assertEquals("Power 5", values.get(CARD).orElseThrow().first().getFirst().text());
        harness.accept(DungeonsTest.chat("DUNGEON BUFF! [VIP] Player1 found a Blessing of Power V!"));
        assertEquals("Power ~10 +5", values.get(CARD).orElseThrow().first().getFirst().text());
        assertTrue(values.get(ESTIMATE).orElseThrow());
        tab("Blessing of Power X");
        harness.accept(DungeonsTest.chat(SplitCues.ENTRY.examples().getFirst()));
        assertFalse(values.get(ESTIMATE).orElseThrow());
        assertEquals("Power 10", values.get(SUMMARY).orElseThrow());
        assertEquals(List.of(Map.of("type", "Power", "level", 5L, "total", 10L, "player", "Player1",
                "source", "chat")), gains);
        now = now.plusSeconds(5);
        harness.ticks(10);
        assertEquals("Power 10", values.get(CARD).orElseThrow().first().getFirst().text());
    }

    @Test
    void changesAreImmediate() {
        tab("Blessing of Stone V\nBlessing of Wisdom V\nBlessing of Life X");
        harness.accept(DungeonsTest.chat("DUNGEON BUFF! You found a Blessing of Power V!"));
        assertEquals("Last: You, Power 5", values.get(CARD).orElseThrow().finder());
        settings.set(FINDER, false);
        assertEquals("", values.get(CARD).orElseThrow().finder());
        settings.set(FLASH_SECONDS, 0L);
        assertEquals("Power ~5", values.get(CARD).orElseThrow().first().getFirst().text());
        for (var setting : List.of(SHOW_LIFE, SHOW_STONE, SHOW_WISDOM)) settings.set(setting, false);
        assertTrue(values.get(CARD).orElseThrow().second().isEmpty());
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        assertEquals("Power 5, Life 10, Stone 5, Wisdom 5", values.get(SUMMARY).orElseThrow());
        settings.set(HUD, true);
        assertTrue(values.get(CARD).isPresent());
    }

    @Test
    void timeAlertOnce() {
        tab("");
        assertTrue(values.get(CARD).isEmpty());
        settings.set(ALERT_TIME, true);
        tab("Blessing of Time V");
        harness.accept(DungeonsTest.chat("DUNGEON BUFF! You found a Blessing of Time V!"));
        assertEquals("Last: You, Time 5", values.get(CARD).orElseThrow().finder());
        assertEquals(1, gains.size());
        assertEquals("tab", gains.getFirst().get("source"));
        assertEquals("Blessing of Time 5", values.get(Id.of("sbu.alert.line")).orElseThrow());
        assertEquals(1L, values.get(Id.of("sbu.alert.line_count")).orElseThrow());
    }

    @Test
    void resetsAndDefaultSilence() {
        tab("Blessing of Power V");
        sidebar("m77CK", "05m 12s");
        assertTrue(values.get(CARD).isPresent());
        sidebar("m77CK", "00m 01s");
        harness.ticks(20);
        empty();
        tab("Blessing of Power X");
        harness.accept(DungeonsTest.chat("DUNGEON BUFF! You found a Blessing of Time V!"));
        assertTrue(values.get(Id.of("sbu.alert.line")).isEmpty());
        location("m88CK", "dungeon");
        sidebar("m88CK", "00m 02s");
        harness.ticks(20);
        empty();
        tab("Blessing of Power I");
        assertTrue(values.get(CARD).isPresent());
        location("m88CK", "hub");
        empty();
    }

    @Test
    void offWithdrawsValues() {
        tab("Blessing of Power V");
        settings.set(Setting.toggle("dungeons.blessings.enabled", true), false);
        harness.kernel().features().refresh();
        empty();
    }

    @Test
    void aRejoinKeepsWhatTheTabShowedBeforeTheProfileLine() {
        harness.accept(new Facts.Connection(true));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        location("m77CK", "dungeon");
        tab("Blessing of Power V");
        harness.accept(DungeonsTest.chat("You are playing on profile: Banana"));
        harness.ticks(20);
        assertEquals(5L, values.get(Id.of("dungeon.blessing_power")).orElseThrow());
        assertEquals("Power 5", values.get(SUMMARY).orElseThrow());
    }
}
