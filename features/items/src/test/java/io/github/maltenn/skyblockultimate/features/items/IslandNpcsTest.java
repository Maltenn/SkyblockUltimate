package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.IslandNpcPatterns;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class IslandNpcsTest {
    private static final String SET = "§7§eClick to set the location of this NPC!";
    private static final String TAIL = "§elocation!";
    private static final SlotItem PLACEABLE = slot(11, "Alchemist", "§7Sells brewing items.", "", SET);
    private static final SlotItem WRAPPED = slot(12, "Farmer", "§eClick to spawn this NPC at your", TAIL);
    private static final SlotItem PLACED = slot(13, "Fisher", "§7Location: §f[§e12§f, §e100§f, §e7§f]", "", SET);
    private static final SlotItem NEGATIVE = slot(14, "Miner", "§7Location: §f[§e-12§f, §e100§f, §e-1,024§f]", TAIL);
    private static final SlotItem LOCKED = slot(15, "Smith", SET, "§cNot unlocked yet!");
    private static final SlotItem CLOSE = slot(49, "Close");

    private ReplayHarness game;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("items.island_npcs"))).toList()));
        warp(1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void warp(int profile) {
        game.warp("mini" + profile, "dynamic", profile == 1 ? "Apple" : "Pear",
                "00000000-0000-0000-0000-00000000000" + profile);
        game.ticks(2);
    }

    private void sidebar(String... lines) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Arrays.stream(lines).map(GameText::of).toList()));
    }

    private static SlotItem slot(int index, String name, String... lore) {
        return new SlotItem(index, "minecraft:player_head", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private void open(String title, SlotItem... slots) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        fill(slots);
    }

    private void fill(SlotItem... slots) {
        game.accept(new Facts.MenuContents(1, List.of(slots)));
    }

    /** Slots with a mark, as the screen asks for them. */
    private Set<Integer> marked() {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var found = new TreeSet<Integer>();
        for (var item : menu.items()) {
            if (game.services().slotOverlays().menuSlotDecoration(item, menu).isPresent()) found.add(item.slot());
        }
        return found;
    }

    private Optional<Long> left() {
        return game.session().values().get(IslandNpcs.LEFT);
    }

    private String draw() {
        var panels = game.services().menuPanels();
        panels.update(new MenuContents(game.kernel().services().get(SkyblockState.class).menu(), List.of()),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        assertTrue(panels.naturalWidth() <= 120, "" + panels.naturalWidth());
        var canvas = new TextCanvas(120, 60);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test
    void marksBothEndingsAndSkipsPlacedOrLocked() {
        sidebar("☀ Stranded");
        open("Island NPCs", PLACEABLE, WRAPPED, PLACED, NEGATIVE, LOCKED, CLOSE);
        assertEquals(Set.of(11, 12), marked());
        assertEquals(Optional.of(2L), left());
        assertTrue(draw().contains("2 NPCs to place"), draw());
        game.accept(new Facts.MenuClosed(1));
        assertTrue(left().isEmpty());
    }

    @Test
    void placingRefreshesTheOpenMenuAndTheLastOneEndsQuiet() {
        sidebar("☀ Stranded");
        open("Island NPCs", PLACEABLE, WRAPPED);
        assertEquals(Set.of(11, 12), marked());
        fill(slot(11, "Alchemist", "Location: [-3, 99, 4]", SET), WRAPPED);
        assertEquals(Set.of(12), marked());
        assertTrue(draw().contains("1 NPC to place"), draw());
        fill(slot(11, "Alchemist", "Location: [-3, 99, 4]", SET), slot(12, "Farmer", "Location: [1, 2, 3]", TAIL));
        assertEquals(Set.of(), marked());
        assertTrue(left().isEmpty());
        assertFalse(draw().contains("place"), draw());
    }

    @Test
    void otherModesAndMenusStayPlain() {
        for (String mode : List.of("♲ Ironman", "Ⓑ Bingo")) {
            sidebar(mode);
            open("Island NPCs", PLACEABLE);
            assertEquals(Set.of(), marked(), mode);
            assertTrue(left().isEmpty());
        }
        sidebar("☀ Stranded");
        // The menu was open all along: the marks follow the mode.
        assertEquals(Set.of(11), marked());
        open("Island NPCs and more", PLACEABLE);
        assertEquals(Set.of(), marked());
        assertTrue(left().isEmpty());
    }

    @Test
    void unknownModeTrustsTheMenuAndAProfileKeepsItsMode() {
        open("Island NPCs", PLACEABLE);
        assertEquals(Set.of(11), marked());
        sidebar("♲ Ironman");
        assertEquals(Set.of(), marked());
        warp(1);
        open("Island NPCs", PLACEABLE);
        assertEquals(Set.of(), marked());
        warp(2);
        open("Island NPCs", PLACEABLE);
        assertEquals(Set.of(11), marked());
    }

    @Test
    void switchesWorkWhileTheMenuIsOpen() {
        sidebar("☀ Stranded");
        open("Island NPCs", PLACEABLE);
        var settings = game.kernel().settings();
        settings.set(IslandNpcs.COUNT, false);
        assertFalse(draw().contains("place"), draw());
        assertEquals(Set.of(11), marked());
        settings.set(IslandNpcs.COUNT, true);
        var enabled = Setting.toggle("items.island_npcs.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertEquals(Set.of(), marked());
        assertTrue(left().isEmpty());
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertEquals(Set.of(11), marked());
        assertTrue(draw().contains("1 NPC to place"), draw());
    }

    @Test
    void readingAndConfidence() {
        assertFalse(IslandNpcReading.unplaced(List.of()));
        assertTrue(IslandNpcReading.unplaced(List.of("Click to set the location of this NPC!", " ")));
        assertFalse(IslandNpcReading.unplaced(List.of("Location: [-1,024.5, 70, 1,000,000]", "location!")));
        assertFalse(IslandNpcReading.unplaced(List.of("Click to change the location!")));
        var catalog = new PatternCatalog();
        MenuTypes.register(catalog);
        for (var pattern : List.of(IslandNpcPatterns.LOCATION, IslandNpcPatterns.SET, IslandNpcPatterns.SPAWN)) {
            var entry = catalog.entries().stream().filter(e -> e.declared().equals(pattern)).findFirst().orElseThrow();
            assertEquals(Confidence.OBSERVED, entry.confidence());
            assertTrue(entry.source().contains("stranded.highlightplacement."));
            assertTrue(entry.source().contains("pattern only"));
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches(), example);
        }
    }
}
