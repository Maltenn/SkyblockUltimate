package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The board as Odin's MelodySim draws it: markers on rows 0 and 4, buttons in column 7 of rows 1 to 3. */
class TerminalMelodyTest {
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> opened = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("dungeon.terminal_opened"), opened::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
        open("Click the button on time!");
    }

    private void open(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
    }

    private void board(int target, int row, int column) {
        var items = new ArrayList<SlotItem>();
        for (int slot = 0; slot < 54; slot++) {
            int r = slot / 9;
            int c = slot % 9;
            boolean lane = c >= 1 && c <= 5;
            String id = (r == 0 || r == 4) && c == target ? "magenta_stained_glass_pane"
                    : r == row && c == column ? "lime_stained_glass_pane"
                    : r == row && lane ? "red_stained_glass_pane"
                    : r >= 1 && r <= 3 && c == 7 ? (r == row ? "lime_terracotta" : "red_terracotta")
                    : r >= 1 && r <= 3 && lane ? "white_stained_glass_pane" : "black_stained_glass_pane";
            items.add(new SlotItem(slot, "minecraft:" + id, null, 1, GameText.of(""), List.of(), false));
        }
        game.accept(new Facts.MenuContents(1, items));
    }

    private String step() {
        return values.get(TerminalMelody.STEP).orElse("");
    }

    private OptionalInt mark(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu)
                .map(mark -> mark.highlight()).orElse(OptionalInt.empty());
    }

    @Test
    void theButtonSaysWhenToClick() {
        board(3, 1, 1);
        assertEquals("wait", step());
        assertTrue(mark(16).isEmpty());
        assertTrue(mark(12).isPresent(), "the cell under the marked column");
        board(3, 1, 2);
        assertEquals("next", step());
        int amber = mark(16).orElseThrow();
        board(3, 1, 3);
        assertEquals("now", step());
        assertNotEquals(amber, mark(16).orElseThrow());
        board(3, 1, 4);
        assertEquals("wait", step(), "it is on its way out");
        board(3, 1, 5);
        board(3, 1, 4);
        assertEquals("next", step());
        game.accept(new Facts.MenuContents(1, List.of()));
        assertEquals("", step());
        assertEquals(List.of(Map.of("terminal", "melody")), opened);
    }

    @Test
    void theNextRowStartsAgain() {
        board(2, 1, 1);
        assertEquals("next", step(), "from the outer column there is one way only");
        board(2, 1, 2);
        board(4, 2, 3);
        assertEquals("wait", step(), "heading unknown on the first look at a row");
        board(4, 2, 4);
        assertEquals("now", step());
        assertTrue(mark(25).isPresent());
        assertTrue(mark(16).isEmpty());
    }

    @Test
    void amberCanBeSwitchedOffAndOtherMenusStayPlain() {
        game.kernel().services().get(Settings.class).set(TerminalMelody.GET_READY, false);
        board(2, 1, 1);
        assertEquals("next", step());
        assertTrue(mark(16).isEmpty());
        open("Chest");
        board(2, 1, 2);
        assertEquals("", step());
        assertTrue(mark(16).isEmpty());
    }
}
