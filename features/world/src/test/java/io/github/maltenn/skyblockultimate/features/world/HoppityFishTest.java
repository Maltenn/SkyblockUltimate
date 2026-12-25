package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.HoppityEggPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HoppityFishTest {
    private static final String LUNCH = "Chocolate Lunch Egg", DINNER = "Chocolate Dinner Egg";
    private static final String FISH = "Rabbit the Fish";
    private static final String TAKEN = "HOPPITY'S HUNT You found Rabbit the Fish!";
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private static final Setting<Boolean> ENABLED = Setting.toggle("world.hoppity_fish.enabled", true);
    private final List<String> events = new ArrayList<>();
    private ReplayHarness game;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                        m.features().stream().filter(f -> f.id().value().equals("world.hoppity_fish")).toList()))
                        .toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Apple", PROFILE);
        game.services().triggers().listenAll((id, data) -> {
            if (id.value().startsWith("world.hoppity_fish_")) events.add(id.value().substring(19) + " " + data.get("meal"));
        });
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private void close() { game.accept(new Facts.MenuClosed(1)); }

    private void open(String title, String... names) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 27));
        items(names);
    }

    /** One item per slot, from slot 10 on. */
    private void items(String... names) {
        var slots = new ArrayList<SlotItem>();
        for (String name : names)
            slots.add(new SlotItem(10 + slots.size(), "minecraft:player_head", null, 1, GameText.of(name), List.of()));
        game.accept(new Facts.MenuContents(1, slots));
    }

    /** The marked slot of the fish and the line beside the menu come and go together. */
    private boolean marked() {
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        boolean slot = menu.stream().flatMap(m -> m.items().stream().filter(i -> i.name().equals(FISH))
                .map(i -> game.services().slotOverlays().menuSlotDecoration(i, m))).anyMatch(d -> d.isPresent());
        boolean line = game.services().menuPanels().update(new MenuContents(menu, List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer())).height() > 0;
        assertEquals(slot, line);
        return slot;
    }

    @Test
    void anEggWithoutTheFishSaysNothing() {
        open(LUNCH);
        assertFalse(marked());
        items("Continue", "Fish the Rabbit");
        assertFalse(marked());
        close();
        assertTrue(events.isEmpty());
        assertTrue(game.said().isEmpty());
    }

    @Test
    void takingItEndsTheMarkEvenWhenTheMenuIsSentAgain() {
        open(LUNCH, FISH);
        assertTrue(marked());
        chat(TAKEN);
        assertFalse(marked());
        items(FISH, "Continue");
        assertFalse(marked());
        close();
        assertEquals(List.of("seen Lunch"), events);
        assertTrue(game.said().isEmpty());
        // The next egg starts over.
        open(DINNER, FISH);
        assertTrue(marked());
        close();
        assertEquals(List.of("seen Lunch", "seen Dinner", "left Dinner"), events);
    }

    @Test
    void onlyYourOwnFishCounts() {
        open(LUNCH, FISH);
        chat("Party > Bob: " + TAKEN);
        chat("Bob: " + TAKEN);
        HoppityEggPatterns.FOUND.examples().forEach(this::chat);
        assertTrue(marked());
        close();
        assertEquals("left Lunch", events.getLast());
    }

    @Test
    void aSecondEggRightAfterTheFirstReportsTheFirst() {
        open(LUNCH, FISH);
        open(DINNER, FISH);
        assertTrue(marked());
        assertEquals(List.of("seen Lunch", "left Lunch", "seen Dinner"), events);
        assertTrue(game.said().toString().contains("Rabbit the Fish left in the Lunch egg"));
        chat(TAKEN);
        close();
        assertEquals(3, events.size());
    }

    @Test
    void aWarpWithTheEggOpenIsNoFishLeftBehind() {
        open(LUNCH, FISH);
        game.warp("mini2", "hub", "Apple", PROFILE);
        assertFalse(marked());
        assertEquals(List.of("seen Lunch"), events);
        assertTrue(game.said().isEmpty());
        open(LUNCH, FISH);
        assertTrue(marked());
        assertEquals(List.of("seen Lunch", "seen Lunch"), events);
        chat(TAKEN);
        close();
    }

    @Test
    void switchedOnOverAnOpenEggMarksWithoutASound() {
        var settings = game.kernel().settings();
        settings.set(HoppityFish.SOUND, true);
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        open(LUNCH, FISH);
        assertFalse(marked());
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        assertTrue(marked());
        items(FISH, "Continue");
        assertTrue(marked());
        assertTrue(events.isEmpty());
        assertTrue(game.alerts().isEmpty());
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        assertFalse(marked());
        assertTrue(game.said().isEmpty());
    }
}
