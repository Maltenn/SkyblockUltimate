package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What a farmer sees around restarts, damaged saves and missing data. 100,000 Wheat is one weight. */
class FarmWeightTest {
    private static final String PROFILE = "12345678-1234-1234-1234-123456789ab1";
    private static final String HOE = "THEORETICAL_HOE_WHEAT_3";
    private Instant now = Instant.parse("2026-12-21T12:00:00Z");
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private ValuePublisher<SkyblockItem> held;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.session().values();
        warp("mini1");
        tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("garden_weight"));
        held = values.publish(SkyblockValues.HELD_ITEM);
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp(String server) { game.warp(server, "garden", "Apple", PROFILE); }

    private Optional<Double> weight(String suffix) {
        return values.get(ValueKey.of("garden.weight" + suffix, Double.class));
    }

    private String card() { return values.get(FarmWeightCard.KEY).orElseThrow().score(); }

    private void collection(String id, String name, String... lore) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Farming Collections"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(10, "minecraft:paper", id, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList()))));
        game.accept(new Facts.MenuClosed(1));
    }

    private void wheat(String total) { collection("WHEAT", "Wheat", "Total Collected: " + total); }

    private void hoe(long counter) { held.set(ToolCheckTest.tool(HOE, counter)); }

    /** Landing on an island without the profile line, which comes later. */
    private void land(String server) {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.Location(server, "SKYBLOCK", null, "garden", null));
        assertTrue(values.get(SkyblockValues.PROFILE_ID).isEmpty());
    }

    private void profileLine() { game.accept(new Facts.Chat(GameText.of("Profile ID: " + PROFILE), false)); }

    @Test
    void harvestsBeforeAnyMenuCountOnTheirOwn() {
        assertTrue(weight("").isEmpty());
        hoe(500_000);
        // What the tool counted before today is not this profile's collection.
        assertTrue(weight("").isEmpty());
        assertTrue(values.get(FarmWeightCard.KEY).isEmpty());
        hoe(600_000);
        assertEquals(1, weight("").orElseThrow());
        assertEquals("~1.00", card());
        assertEquals("Wheat", values.get(ValueKey.of("garden.weight_top_crop", String.class)).orElseThrow());
        hoe(800_000);
        assertEquals(3, weight("").orElseThrow());
        assertTrue(game.said().isEmpty());
    }

    @Test
    void harvestsBeforeTheProfileLineAreKept() {
        hoe(0);
        hoe(300_000);
        land("mini2");
        hoe(300_000);
        hoe(400_000);
        profileLine();
        assertEquals(4, weight("").orElseThrow(), "no menu read yet");
        wheat("1,000,000");
        assertEquals(10, weight("").orElseThrow());
        land("mini3");
        hoe(500_000);
        hoe(600_000);
        profileLine();
        assertEquals(12, weight("").orElseThrow(), "on top of the collection");
    }

    @Test
    void aWarpKeepsTheWeightAndTheSession() {
        wheat("1,000,000");
        hoe(0);
        hoe(100_000);
        assertEquals(1, weight("_session").orElseThrow());
        warp("mini2");
        assertEquals(11, weight("").orElseThrow());
        assertEquals(1, weight("_session").orElseThrow());
        assertEquals(1, weight("_today").orElseThrow());
        game.warp("mini3", "hub", "Apple", PROFILE);
        assertEquals(11, weight("").orElseThrow());
        assertTrue(values.get(FarmWeightCard.KEY).isEmpty());
    }

    @Test
    void damagedBaselinesCostTheGainsNotTheWeight() {
        wheat("1,000,000");
        hoe(0);
        hoe(100_000);
        tracker.setLabel("session_start", "damaged");
        tracker.setLabel("day", "2026-12-21=damaged");
        tracker.setLabel("history", "damaged\n2026-12-20=damaged\n2026-12-19=900");
        warp("mini2");
        assertEquals(List.of(), game.errors());
        assertEquals("~11.00", card());
        assertTrue(weight("_session").isEmpty());
        assertTrue(values.get(FarmWeightCard.KEY).orElseThrow().details().contains("2026-12-19  9.00"));
        hoe(100_001);
        hoe(200_001);
        assertEquals(1, weight("_session").orElseThrow());
        assertEquals(1, weight("_today").orElseThrow());
    }

    @Test
    void midnightEndsTheDayNotTheSession() {
        wheat("1,000,000");
        hoe(0);
        hoe(200_000);
        now = now.plusSeconds(86_400);
        hoe(200_001);
        assertTrue(weight("_today").isEmpty());
        assertEquals(2, weight("_session").orElseThrow());
        hoe(300_001);
        assertEquals(1, weight("_today").orElseThrow());
        assertEquals(3, weight("_session").orElseThrow());
    }

    @Test
    void anotherToolOrAResetCounterIsNoHarvest() {
        wheat("1,000,000");
        hoe(500_000);
        held.clear();
        hoe(900_000);
        hoe(100);
        assertEquals(10, weight("").orElseThrow());
        assertTrue(weight("_session").isEmpty());
        hoe(100_100);
        assertEquals(11, weight("").orElseThrow());
    }

    @Test
    void theProfileChoiceCountsTheWholeCoop() {
        collection("WHEAT", "Wheat", "Total Collected: 1,371,960", "Co-op Contributions:", "[MVP+] Alex: 2.7k");
        // The own share is not in the list, so there is none to show.
        assertTrue(weight("").isEmpty());
        settings.set(FarmWeight.COLLECTIONS, "profile");
        assertEquals(13.72, weight("").orElseThrow());
        settings.set(FarmWeight.COLLECTIONS, "own");
        assertTrue(weight("").isEmpty());
    }

    @Test
    void theCardFollowsItsChoicesWhileTheWeightStays() {
        wheat("1,000,000");
        settings.set(FarmWeight.ISLANDS, "hub, dynamic");
        assertTrue(values.get(FarmWeightCard.KEY).isEmpty());
        settings.set(FarmWeight.ISLANDS, "hub, garden");
        assertEquals("~10.00", card());
        settings.set(FarmWeight.CARD, false);
        assertTrue(values.get(FarmWeightCard.KEY).isEmpty());
        settings.set(FarmWeight.CARD, true);
        settings.set(FarmWeight.COSTS, "nonsense");
        assertEquals("~10.00", card());
        assertTrue(values.get(FarmWeightCard.KEY).orElseThrow().details().getFirst().endsWith(". Using the built-in numbers"));
        assertEquals(10, weight("").orElseThrow());
    }
}
