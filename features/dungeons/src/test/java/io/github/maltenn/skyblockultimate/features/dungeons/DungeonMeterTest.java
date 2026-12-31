package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DungeonMeterTest {
    private static final String ONE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String TWO = "791d6a3b-23ea-4541-80b5-771facc73b17";
    private static final String MENU = "Catacombs RNG Meter";
    private static final String NONE = "You don't have an RNG drop selected.";
    private ReplayHarness game;
    private Values values;
    private Tracker tracker;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> alerts = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var id = Id.of("dungeons.rng_meter");
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream().filter(f -> f.id().equals(id)).toList())).showNotices();
        values = game.kernel().services().get(Values.class);
        tracker = game.kernel().services().get(Trackers.class).tracker(id);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.services().triggers().listen(Id.of("dungeon.rng.alert"), alerts::add);
        game.warp("mini1", "dungeon_hub", "Apple", ONE);
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private static SlotItem item(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private void menu(String title, SlotItem... slots) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(slots)));
    }

    private Optional<SlotDecoration> mark(int slot) {
        var open = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(open.item(slot).orElseThrow(), open);
    }

    private void side(String... lines) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Arrays.stream(lines).map(GameText::of).toList()));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private void run(String key) {
        game.warp("mini2", "dungeon", "Apple", ONE);
        side("The Catacombs (" + key + ")");
        chat(SplitCues.START.examples().getFirst());
    }

    @Test void overview() {
        menu(MENU, item(10, "RNG Meter", "Catacombs (F1)", NONE, "Stored Score: 1,234"),
                item(11, "RNG Meter", "Catacombs (M1)", "Dungeon Score: 1.5k/2k"),
                item(12, "RNG Meter", "Catacombs (F2)"));
        assertEquals("F1", mark(10).orElseThrow().text().orElseThrow());
        assertTrue(mark(10).orElseThrow().highlight().isPresent());
        assertEquals(1234, MeterReading.decode(tracker.label("F1").orElseThrow()).score());
        assertEquals("M1", mark(11).orElseThrow().text().orElseThrow());
        assertEquals("75%", mark(11).orElseThrow().corner().orElseThrow());
        assertTrue(mark(12).orElseThrow().highlight().isEmpty());
        assertTrue(lines.isEmpty());
    }

    @Test void selectedAndSlayer() {
        menu("M7 RNG Meter", item(10, "Handle", "▶ SELECTED!", "Dungeon Score: 1.5M/2M"),
                item(11, "Book", "NOT SELECTED", "Dungeon Score: 1.5M/2k"));
        assertTrue(mark(10).orElseThrow().highlight().isPresent());
        assertEquals("75%", mark(10).orElseThrow().text().orElseThrow());
        assertTrue(mark(11).isEmpty());
        menu("Revenant Horror RNG Meter", item(10, "Heart", "SELECTED", "Slayer XP: 1,000/7,977"));
        assertTrue(mark(10).isEmpty());
        run("M7");
        assertEquals("Handle", values.get(DungeonMeter.DROP).orElseThrow());
        assertEquals(75.0, values.get(DungeonMeter.PERCENT).orElseThrow());
        assertTrue(lines.isEmpty());
    }

    @Test void onlyExplicitEmptyWarnsOnceAcrossWarps() {
        menu(MENU, item(10, "RNG Meter", "Catacombs (F1)", NONE));
        run("M1");
        run("F2");
        assertTrue(lines.isEmpty());
        run("F1");
        run("F1");
        assertEquals(1, lines.size());
        assertEquals(List.of(Map.of("floor", "F1", "reason", "missing")), alerts);
    }

    @Test void anIconWithoutTheEmptyLineIsNoLongerMissing() {
        menu(MENU, item(10, "RNG Meter", "Catacombs (F1)", NONE, "Stored Score: 1,234"));
        menu(MENU, item(10, "RNG Meter", "Catacombs (F1)", "Selected Drop", "Necron's Handle"));
        assertEquals(new MeterReading("Necron's Handle", 1234, -1), MeterReading.decode(tracker.label("F1").orElseThrow()));
        run("F1");
        assertTrue(lines.isEmpty(), lines.toString());
    }

    @Test void existingQueueIsBaselineUntilEntry() {
        menu(MENU, item(10, "RNG Meter", "Catacombs (F1)", NONE));
        game.warp("mini3", "dungeon_hub", "Apple", ONE);
        side("Queued: The Catacombs", "Tier: Floor I");
        side("Queued: The Catacombs", "Tier: Floor I", "Position: #2 Since: 00:01");
        assertTrue(lines.isEmpty());
        chat(NextRunPatterns.ENTERED.examples().getFirst());
        assertEquals(1, alerts.size());
    }

    @Test void labelOnAnotherSlotIdentifiesSelection() {
        menu(MENU, item(10, "RNG Meter", "Catacombs (M1)", NONE, "Stored Score: 1,234"));
        menu("Floor I RNG Meter", item(10, "RNG Meter", "Catacombs (M1)"),
                item(11, "Book", "SELECTED"));
        assertEquals(new MeterReading("Book", 1234, -1), MeterReading.decode(tracker.label("M1").orElseThrow()));
        run("M1");
        assertTrue(lines.isEmpty());
    }

    @Test void queueNeedsBothLines() {
        menu(MENU, item(10, "RNG Meter", "Catacombs (F6)", NONE));
        side("Queued: The Catacombs");
        side("Tier: Floor VI");
        assertTrue(lines.isEmpty());
        side("Queued: The Catacombs", "Tier: Floor VI");
        assertEquals(1, lines.size());
        run("F6");
        assertEquals(1, alerts.size());
    }

    @Test void masterEntryAndProfileIsolation() {
        menu(MENU, item(10, "RNG Meter", "Catacombs (M1)", NONE));
        chat(NextRunPatterns.ENTERED.examples().getFirst());
        assertTrue(lines.isEmpty());
        chat(NextRunPatterns.ENTERED.examples().getLast());
        assertEquals(1, alerts.size());
        game.warp("mini3", "dungeon", "Banana", TWO);
        side("The Catacombs (M1)", "Time Elapsed: 1s");
        assertEquals(1, alerts.size());
        assertTrue(tracker.label("M1").isEmpty());
        run("M1");
        assertEquals(1, alerts.size());
    }

    @Test void damagedAndLateRun() {
        tracker.setLabel("F1", "oops|0|!");
        run("F1");
        menu(MENU, item(10, "RNG Meter", "Catacombs (F1)", NONE));
        game.warp("mini4", "dungeon", "Apple", ONE);
        side("The Catacombs (F1)", "Time Elapsed: 48s");
        assertTrue(lines.isEmpty());
    }

    @Test void crossingNeedsNewMenuEvidence() {
        menu("Catacombs (F1) RNG Meter", item(10, "Book", "SELECTED", "Dungeon Score: 74,999/75,000"));
        run("F1");
        chat("Team Score: 300 (S+)");
        assertTrue(lines.isEmpty());
        var full = item(10, "Book", "SELECTED", "Dungeon Score: 489,850/75,000");
        menu("Catacombs (F1) RNG Meter", full);
        assertEquals(100.0, values.get(DungeonMeter.PERCENT).orElseThrow());
        assertEquals(List.of(Map.of("floor", "F1", "reason", "full")), alerts);
        run("F1");
        chat("Team Score: 300 (S+)");
        menu("Catacombs (F1) RNG Meter", full);
        assertEquals(1, alerts.size());
    }

    // The layout of a selected drop in our recording of a slayer meter. The numbers are made up.
    @Test void selectedDropHasOnlyThePaddedProgressLine() {
        menu("Catacombs (F1) RNG Meter",
                item(10, "Book", "Progress: 10.0%", "                    1,234/12,340", "", "SELECTED"),
                item(11, "Handle", "Dungeon Score: 1,234/75,000", "", "Click to select!"),
                item(48, "Reset RNG Drop", "Selected Drop", "Book"));
        assertEquals(new MeterReading("Book", 1234, 12_340), MeterReading.decode(tracker.label("F1").orElseThrow()));
        assertEquals("10%", mark(10).orElseThrow().text().orElseThrow());
        assertTrue(mark(11).isEmpty());
        assertTrue(mark(48).isEmpty());
        menu(MENU, item(10, "RNG Meter", "Catacombs (M1)", "", "Selected Drop", "Matcha Dye", "",
                "Progress: 50.0%", "                    5k/10k"));
        assertEquals(new MeterReading("Matcha Dye", 5000, 10_000),
                MeterReading.decode(tracker.label("M1").orElseThrow()));
    }

    @Test void reselectionReplacesEmptyWithoutInventingProgress() {
        menu(MENU, item(10, "RNG Meter", "Catacombs (F1)", NONE));
        chat(MeterPatterns.RESELECT.examples().getFirst());
        run("F1");
        assertEquals("Enchanted Book (Rejuvenate I)", values.get(DungeonMeter.DROP).orElseThrow());
        assertTrue(values.get(DungeonMeter.PERCENT).isEmpty());
        assertTrue(lines.isEmpty());
    }

    @Test void patterns() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni RngMeterInventory.kt", MeterPatterns.OVERVIEW, MeterPatterns.TITLE,
                MeterPatterns.ICON, MeterPatterns.FLOOR, MeterPatterns.EMPTY, MeterPatterns.SELECTED);
        catalog.observed("SkyHanni TestCopyRngMeterValues.kt", MeterPatterns.SCORE);
        catalog.observed("SkyHanni DungeonsAchievements.kt", MeterPatterns.RESELECT);
        catalog.observed("SkyHanni 9.8.0 ScoreboardPattern.kt", MeterPatterns.QUEUE, MeterPatterns.TIER);
        catalog.unverified(MeterPatterns.DETAIL, MeterPatterns.STORED, MeterPatterns.HEADER, MeterPatterns.PROGRESS);
        for (var entry : catalog.entries()) {
            var pattern = entry.declared();
            assertEquals(entry.source().equals("no reference") ? Confidence.UNVERIFIED : Confidence.OBSERVED,
                    entry.confidence());
            for (var example : pattern.examples()) assertTrue(catalog.compiled(pattern).matcher(example).matches());
        }
    }
}
