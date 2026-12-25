package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class EggWarpsTest {
    private long now = (EggClockTest.START + 700) * 1000L;
    private ReplayHarness game;
    private Tracker tracker;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                feature -> feature.id().value().equals("world.hoppity_eggs"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        warp(1);
        tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("world_hoppity"));
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void warp(int profile) {
        game.warp("mini" + profile + "A", "hub", "Apple", "00000000-0000-0000-0000-00000000000" + profile);
    }

    private static MenuItem item(int slot, String name, String... lore) {
        return new MenuItem(slot, "minecraft:player_head", Optional.empty(), 1, name, List.of(lore));
    }

    // Names, commands and layout: live 2026-12-14.
    private static final Menu TRAVEL = new Menu("fast_travel", "Fast Travel", Optional.empty(), 54, List.of(
            item(10, "SkyBlock Hub", "/warp hub"), item(11, "Dungeon Hub - Spawn", "/warp dungeon_hub"),
            item(12, "Deep Caverns - Spawn", "/warp deep"), item(13, "The Park - Spawn", "/warp park"),
            item(14, "Private Island", "/warp home"), item(48, "Go Back")));

    private Optional<String> mark(int slot) { return mark(TRAVEL, slot); }

    private Optional<String> mark(Menu menu, int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu)
                .flatMap(SlotDecoration::corner);
    }

    private String hover(int slot) {
        var panels = game.services().menuPanels();
        panels.refresh();
        panels.hover(TRAVEL, TRAVEL.item(slot).orElseThrow(), false, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(180, 40);
        panels.hoverDrawList().replay(canvas);
        return canvas.toString();
    }

    /** The first places of an island, as if this profile had found an egg at each. */
    private void visit(String island, int places) {
        tracker.setLabel("spots", EggSpots.bundled().stream().filter(s -> s.island().equals(island)).limit(places)
                .map(EggSpots.Spot::key).collect(Collectors.joining(";")));
        warp(1);
    }

    private void collection(MenuItem... rabbits) {
        game.kernel().events().post(new MenuChanged(Optional.of(new Menu("unknown", "(1/17) Hoppity's Collection",
                Optional.empty(), 54, List.of(rabbits))), Optional.empty()));
        game.kernel().events().post(new MenuChanged(Optional.empty(), Optional.empty()));
    }

    private static MenuItem rabbit(String requirement, String... text) {
        var lore = new ArrayList<>(List.of("You have not found this rabbit yet!", "", requirement));
        lore.addAll(List.of(text));
        lore.addAll(List.of("", "COMMON RABBIT"));
        return item(11, "Rabbit", lore.toArray(String[]::new));
    }

    @Test void theCollectionCountsWhatWasFoundBefore() {
        assertTrue(mark(12).isEmpty(), "nothing is known");
        assertTrue(hover(12).contains("Open Hoppity's Collection"));
        collection(rabbit("✖ Requirement 6/15", "Find 15 unique egg locations in", "the Deep Caverns."),
                rabbit("✔ Requirement", "Find 15 unique egg locations in The", "Park."),
                rabbit("✖ Requirement 651/1,000", "Find 1,000 rabbits."));
        assertEquals(Optional.of("9"), mark(12));
        assertTrue(mark(13).isEmpty(), "finished");
        assertTrue(hover(12).contains("6/15") && hover(13).contains("15/15"), hover(12));
        assertFalse(hover(12).contains("Open Hoppity"));
        assertTrue(mark(10).isEmpty() && mark(14).isEmpty() && mark(48).isEmpty());
        assertFalse(hover(14).contains("Hoppity"));

        visit("deep_caverns", 2);
        assertEquals(Optional.of("~7"), mark(12), "two more since then");
        collection(rabbit("✖ Requirement 7/15", "Find 15 unique egg locations in the Deep", "Caverns."));
        assertEquals(Optional.of("8"), mark(12), "one of them was not new");
        warp(2);
        assertTrue(mark(12).isEmpty(), "another profile");
    }

    @Test void ownVisitsAloneAreAnEstimate() {
        visit("dungeon_hub", 6);
        assertEquals(Optional.of("~9"), mark(11));
        assertTrue(hover(11).contains("~6/15") && hover(11).contains("Open Hoppity's Collection"), hover(11));
        visit("dungeon_hub", 15);
        assertTrue(mark(11).isEmpty());
        assertTrue(hover(11).contains("15/15") && !hover(11).contains("Open Hoppity"), hover(11));
    }

    @Test void anEstimateNeverFinishesAnIsland() {
        collection(rabbit("✖ Requirement 13/15", "Find 15 unique egg locations in the Deep Caverns."));
        visit("deep_caverns", 5);
        assertEquals(Optional.of("~1"), mark(12));
    }

    @Test void onlyDuringTheHuntAndOnTheMainPage() {
        visit("hub", 5);
        assertEquals(Optional.of("~10"), mark(10));
        var hub = new Menu("fast_travel", "Hub Warps", Optional.empty(), 54, List.of(item(10, "Hub", "/warp hub")));
        assertTrue(mark(hub, 10).isEmpty());
        game.kernel().settings().set(HoppityEggs.WARP_COUNT, false);
        assertTrue(mark(10).isEmpty());
        assertFalse(hover(10).contains("Egg places"));
        game.kernel().settings().set(HoppityEggs.WARP_COUNT, true);
        assertTrue(mark(10).isPresent());
        now += 40L * 24 * 3600 * 1000 / 12;
        game.ticks(40);
        assertTrue(mark(10).isEmpty(), "the Hunt is over");
    }

    @Test void anIslandCountsUnderEitherOfItsNames() {
        var mine = new Menu("fast_travel", "Fast Travel", Optional.empty(), 54, List.of(item(10, "Golemforge", "/warp golem")));
        collection(rabbit("✖ Requirement 4/15", "Find 15 unique egg locations in the Golemforge."));
        assertEquals(Optional.of("11"), mark(mine, 10));
        collection(rabbit("✖ Requirement 5/15", "Find 15 unique egg locations in the Gold Mine."));
        assertEquals(Optional.of("10"), mark(mine, 10));
    }

    @Test void aDamagedSaveIsReadAgain() {
        tracker.setLabel("unique1", "deep_caverns:x:15:0,the_park:3,,hub:4:0:0,the_end:2:15:0");
        warp(1);
        assertTrue(mark(12).isEmpty() && mark(13).isEmpty() && mark(10).isEmpty());
        collection(rabbit("✖ Requirement 6/15", "Find 15 unique egg locations in the Deep Caverns."));
        assertEquals(Optional.of("9"), mark(12));
    }
}
