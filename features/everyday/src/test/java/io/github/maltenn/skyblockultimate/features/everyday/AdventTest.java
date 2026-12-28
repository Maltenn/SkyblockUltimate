package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The texts are those of the live recording 2026-12-14-menus. */
class AdventTest {
    private static final String ID = "00000000-0000-0000-0000-000000000001";
    private Instant now = Instant.parse("2026-12-14T17:00:00Z");
    private ReplayHarness game;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        assertFalse(game.kernel().settings().get(Advent.REMINDER), "off until the player asks");
        game.kernel().settings().set(Advent.REMINDER, true);
        warp();
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void warp() {
        game.warp("mini1", "hub", "Apple", ID);
        game.ticks(200);
    }

    private void at(String time) {
        now = Instant.parse(time);
        game.ticks(200);
    }

    private static SlotItem day(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                List.of(lore).stream().map(GameText::of).toList());
    }

    private static SlotItem gifts(int slot, String name, String marks, String end) {
        return day(slot, name, "Advent Reward", "", "Rewards:", " 1st Gift " + marks.charAt(0),
                " 2nd Gift " + marks.charAt(1), " 3rd Gift " + marks.charAt(2), "", end);
    }

    private void open(SlotItem... days) {
        game.accept(new Facts.MenuOpened(1, GameText.of("SkyBlock Advent Calendar 2026"), 54));
        game.accept(new Facts.MenuContents(1, List.of(days)));
    }

    private boolean marked(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu).isPresent();
    }

    private long said() {
        return game.said().stream().filter(s -> s.startsWith("everyday.advent")).count();
    }

    @Test
    void marksOnlyDaysWithoutAGift() {
        open(gifts(10, "December 1st", "✔✖✖", "Click to open!"), gifts(13, "December 4th", "✖✖✖", "Click to open!"),
                gifts(15, "December 6th", "✔✔✔", "Reward claimed!"),
                day(28, "December 15th", "Advent Reward", "", "Reward still a mystery!", "", "Locked!"));
        assertFalse(marked(10));
        assertTrue(marked(13));
        assertFalse(marked(15));
        assertFalse(marked(28));
        game.kernel().settings().set(Advent.MARK, false);
        assertFalse(marked(13));
    }

    @Test
    void remindsOnceADayAndGivesUpWhenIgnored() {
        at("2026-12-15T17:00:00Z");
        assertEquals(0, said(), "never opened the calendar");
        open(gifts(24, "December 15th", "✔✖✖", "Click to open!"));
        game.accept(new Facts.MenuClosed(1));
        at("2026-12-16T04:59:00Z");
        assertEquals(0, said(), "still the 15th for Hypixel");
        at("2026-12-16T05:01:00Z");
        assertEquals(1, said());
        warp();
        at("2026-12-16T20:00:00Z");
        assertEquals(1, said());
        at("2026-12-17T20:00:00Z");
        at("2026-12-18T20:00:00Z");
        at("2026-12-19T20:00:00Z");
        assertEquals(3, said(), "three days without a look");
        open(gifts(24, "December 15th", "✔✖✖", "Click to open!"), gifts(33, "December 19th", "✖✖✖", "Click to open!"));
        game.accept(new Facts.MenuClosed(1));
        game.ticks(200);
        assertEquals(3, said(), "just looked");
        at("2026-12-20T20:00:00Z");
        assertEquals(4, said());
        at("2026-12-26T20:00:00Z");
        at("2027-12-02T20:00:00Z");
        assertEquals(4, said());
    }

    @Test
    void patternsMatchTheirExamples() {
        var catalog = new PatternCatalog();
        Advent.registerPatterns(catalog::observed);
        assertEquals(AdventPatterns.ALL.size(), catalog.entries().size());
        for (var pattern : AdventPatterns.ALL) {
            for (var example : pattern.examples()) {
                assertTrue(catalog.compiled(pattern).matcher(example).matches(), example);
            }
        }
    }
}
