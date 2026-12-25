package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SwitchMarksTest {
    private static final String ON = "Click to disable!";
    private static final String OFF = "Click to enable!";
    @TempDir Path dir;
    private ReplayHarness game;
    private Menu menu;

    @BeforeEach void start() {
        game = ReplayHarness.withServices(dir, InstantSource.system(),
                feature -> feature.id().value().equals("items.menu_state"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach void clean() { assertEquals(List.of(), game.errors()); }

    private static SlotItem icon(int slot, String... lore) {
        return new SlotItem(slot, "minecraft:potion", null, 1, GameText.of("Thing " + slot), Stream.of(lore).map(GameText::of).toList());
    }

    private void open(String title, SlotItem... icons) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(icons)));
        menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private Optional<SlotDecoration> mark(int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    @Test void switchedOffEffectsStandOut() {
        open("Toggle Potion Effects", icon(10, "Some effect", "", ON), icon(11, "Some effect", "", OFF), icon(12, ON), icon(13));
        assertTrue(mark(10).isEmpty());
        assertTrue(mark(11).orElseThrow().highlight().isPresent());
        assertTrue(mark(13).isEmpty());
        game.kernel().services().get(Settings.class).set(SwitchMarks.OFF, false);
        assertTrue(mark(11).isEmpty());
    }

    @Test void oneSwitchAmongOtherIconsIsNoList() {
        open("Strength ➜ Flat Bonuses", icon(10, "+5"), icon(50, "Enabled: OFF", "", OFF));
        assertTrue(mark(50).isEmpty());
    }

    @Test void finishedTasksGetACheck() {
        open("Tasks ➜ Slaying", icon(10, "Total Progress: 100%", "", "Click to view tasks!"), icon(11, "Total Progress: 97.9%"),
                icon(12, "You have completed this task!"), icon(13, "Progress to Complete Category: 100%"));
        for (int slot : List.of(10, 12, 13)) assertEquals("✔", mark(slot).orElseThrow().corner().orElseThrow());
        assertTrue(mark(11).isEmpty());
        game.kernel().services().get(Settings.class).set(SwitchMarks.DONE, false);
        assertTrue(mark(10).isEmpty());
    }
}
