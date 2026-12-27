package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Another player's Garden, in the order the live recording of 2026-12-14 sends a warp: tab list before title. */
class GuestGardenTest {
    @TempDir
    Path folder;

    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.parse("2026-12-14T12:00:00Z"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void arrive(String server) {
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location(server, "SKYBLOCK", null, "garden", null));
        title("");
        game.ticks(9);
    }

    private void title(String title) {
        game.accept(new Facts.Scoreboard(GameText.of(title), List.of(GameText.of("12/14/26 mini70CE"))));
    }

    private void tab(int pests, String timeLeft, String... visitors) {
        var lines = new ArrayList<>(List.of("          Coop (3)", "Player15", "", "               Info",
                "Area: Garden", "Composter:", " Organic Matter: 2k", " Fuel: 220k", " Time Left: " + timeLeft,
                " Stored Compost: 60", "Pests:", " Alive: " + pests, " Plots: 3, 5", " Spray: None",
                " Repellent: None", " Cooldown: 2m", "Pest Traps: 1/3", " Full Traps: #1", " No Bait: #1",
                "Visitors: (" + visitors.length + ")"));
        for (String visitor : visitors) lines.add(" " + visitor);
        lines.add(" Next Visitor: 5m");
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines.stream().map(GameText::of).toList()));
    }

    @Test
    void theOwnersPestsTrapsComposterAndVisitorsAreNotYours() {
        arrive("mini70CE");
        tab(5, "INACTIVE", "A", "B", "C", "D", "E");
        game.ticks(2);
        title("SKYBLOCK GUEST");
        game.ticks(100);
        tab(8, "INACTIVE", "A", "B", "C", "D", "E");
        game.ticks(40);
        assertEquals(List.of(), game.alerts());
        assertTrue(values.get(Pests.ALIVE).isEmpty());
        assertTrue(values.get(Fortune.PENALTY).isEmpty());
        assertFalse(GardenHud.content(values).toString().contains("% Fortune"));
        assertTrue(values.get(Visitors.COUNT).isEmpty());
        assertTrue(values.get(Composter.FUEL).isEmpty());
        assertTrue(values.get(SkyblockValues.GUEST).orElseThrow());
    }

    @Test
    void aTitleWithAModeSymbolIsStillAVisit() {
        arrive("mini70CE");
        title("SKYBLOCK GUEST \u2672");
        tab(5, "INACTIVE", "A");
        assertTrue(values.get(SkyblockValues.GUEST).orElseThrow());
        assertTrue(values.get(Pests.ALIVE).isEmpty());
        assertEquals(List.of(), game.alerts());
    }

    @Test
    void yourOwnGardenIsReadAsSoonAsItsTitleComes() {
        arrive("mini70CE");
        tab(1, "1h 2m", "A");
        game.ticks(2);
        title("SKYBLOCK");
        assertEquals(1L, values.get(Pests.ALIVE).orElseThrow());
        assertEquals(1L, values.get(Visitors.COUNT).orElseThrow());
        assertFalse(values.get(SkyblockValues.GUEST).orElse(false));
    }

    @Test
    void aTitleThatNeverComesHoldsNothingForLong() {
        arrive("mini70CE");
        tab(1, "1h 2m", "A");
        game.ticks(45);
        assertEquals(1L, values.get(Pests.ALIVE).orElseThrow());
    }
}
