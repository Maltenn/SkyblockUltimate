package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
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
import org.junit.jupiter.api.io.TempDir;

class VacuumTrackerTest {
    private long now = 100_000;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final List<String> lines = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, island, null));
    }

    private void tab(int alive, String bonus) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of("               Info", "Area: Garden", " Server: mini70CE", "Pests:",
                        " Alive: " + alive, " Bonus: " + bonus).stream().map(GameText::of).toList()));
    }

    private List<Map<String, Object>> listen(String key) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("garden." + key), events::add);
        return events;
    }

    private Element card() {
        return VacuumTracker.widget().content().apply(values);
    }

    private void advance(int seconds) {
        now += seconds * 1000L;
        game.ticks(seconds * 20);
    }

    private void cleared() {
        for (var key : List.of(VacuumTracker.PESTS, VacuumTracker.HAND_IN, VacuumTracker.READY,
                VacuumTracker.BONUS, VacuumTracker.SECONDS)) assertTrue(values.get(key).isEmpty(), key.toString());
        assertEquals(Element.EMPTY, card());
    }

    @Test
    void quietLineAlongsidePestTitleAndLiveBonusTransitions() {
        var ready = listen("vacuum_ready");
        var started = listen("pest_bonus_started");
        var ended = listen("pest_bonus_ended");
        cleared();
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(VacuumReadTest.bag("a", 444));
        assertTrue(values.get(VacuumTracker.READY).isEmpty());
        assertFalse(card().toString().contains("Bonus"));
        tab(1, "INACTIVE");
        assertTrue(ended.isEmpty());
        assertEquals(444L, values.get(VacuumTracker.PESTS).orElseThrow());
        assertEquals(200L, values.get(VacuumTracker.HAND_IN).orElseThrow());
        assertEquals(0L, values.get(VacuumTracker.BONUS).orElseThrow());
        assertTrue(values.get(VacuumTracker.READY).orElseThrow());
        assertTrue(card().toString().contains("Ready"));
        advance(4);
        assertTrue(lines.isEmpty());
        tab(4, "INACTIVE");
        advance(1);
        held.clear();
        game.kernel().events().post(new InventorySnapshot(Map.of()));
        assertTrue(card().toString().contains("Vacuum not in inventory"));
        assertEquals(List.of("Vacuum ready · +200 Fortune"), lines);
        assertEquals(List.of(Map.of("pests", 444L, "fortune", 200L)), ready);
        assertEquals(List.of("title 4 pests · −5% Fortune", "sound BELL"), game.alerts());

        tab(4, "+200\uE051 5m 2s");
        advance(2);
        assertEquals(302L, values.get(VacuumTracker.SECONDS).orElseThrow());
        assertEquals(200L, values.get(VacuumTracker.BONUS).orElseThrow());
        assertFalse(values.get(VacuumTracker.READY).orElseThrow());
        assertTrue(card().toString().contains("+200 Fortune · 5m 2s left"));
        tab(4, "+200 8s");
        assertEquals(List.of(Map.of("fortune", 200L, "seconds", 302L)), started);
        tab(4, "INACTIVE");
        assertTrue(values.get(VacuumTracker.SECONDS).isEmpty());
        assertEquals(List.of(Map.of("pests", 444L)), ended);
        assertEquals(2, ready.size());
        location("hub");
        cleared();
        assertFalse(game.hud().widgets().contains(VacuumTracker.widget().id()));
    }

    @Test
    void settingsApplyImmediatelyAndProfileResetDropsBothReadings() {
        var ready = listen("vacuum_ready");
        var widget = VacuumTracker.widget();
        assertTrue(widget.content().apply(widget.previewReader()).toString().contains("27/40"));
        tab(1, "INACTIVE");
        game.kernel().events().post(new InventorySnapshot(Map.of(9, VacuumReadTest.bag("b", 27))));
        advance(6);
        assertTrue(card().toString().contains("27/40"));
        assertTrue(card().toString().contains("+135"));
        settings.set(VacuumTracker.HUD, false);
        settings.set(VacuumTracker.ALERT, false);
        settings.set(VacuumTracker.GOAL, 27L);
        assertFalse(game.hud().widgets().contains(widget.id()));
        assertTrue(lines.isEmpty());
        assertEquals(List.of(Map.of("pests", 27L, "fortune", 135L)), ready);
        settings.set(VacuumTracker.HUD, true);
        assertTrue(game.hud().widgets().contains(widget.id()));
        // The first id after joining names the profile these readings already belong to.
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        assertEquals(27L, values.get(VacuumTracker.PESTS).orElseThrow());
        assertEquals(1, ready.size());
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false));
        cleared();
    }

    @Test
    void firstActiveReadingIsSilentAndUnknownBreaksContinuity() {
        var started = listen("pest_bonus_started");
        var ended = listen("pest_bonus_ended");
        tab(1, "+200 29m");
        tab(1, "???");
        cleared();
        tab(1, "+200 8s");
        assertTrue(started.isEmpty());
        assertTrue(ended.isEmpty());
        tab(1, "INACTIVE");
        assertEquals(List.of(Map.of("pests", -1L)), ended);
    }

    @Test
    void theBonusRunningOutIsOneLineWhenPestsWait() {
        tab(1, "+200 8s");
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(VacuumReadTest.bag("a", 12));
        tab(1, "INACTIVE");
        tab(1, "INACTIVE");
        assertEquals(List.of("Phillip's bonus is over · 12 pests to hand in"), lines);
    }
}
