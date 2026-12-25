package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What is read once and kept must follow new text and corrected expressions. */
class SharedReadingsTest {
    private ReplayHarness game;

    @AfterEach void undo() {
        TextPattern.applyRemote(Map.of(), ignored -> false);
    }

    private void start(Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.parse("2026-12-14T12:00:00Z"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon_hub", null));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b11"), false));
    }

    private void page(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        repaint(items);
    }

    private void repaint(SlotItem... items) {
        game.accept(new Facts.MenuContents(1, List.of(items)));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private static SlotItem icon(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private Optional<SlotDecoration> mark(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    @Test void theSidebarIsReadAgainAfterACorrection() {
        var side = List.of("The Catacombs (F7)", "Time Elapsed: 1m 12s");
        assertEquals("F7", DungeonText.floor(side).orElseThrow());
        assertEquals(72, DungeonText.seconds(side).orElseThrow());
        assertEquals("M3", DungeonText.floor(List.of("The Catacombs (M3)")).orElseThrow());
        assertEquals("F7", DungeonText.floor(side).orElseThrow());
        TextPattern.applyRemote(Map.of(), DungeonText.TIME.key()::equals);
        assertTrue(DungeonText.seconds(side).isEmpty());
        assertEquals("F7", DungeonText.floor(side).orElseThrow());
        TextPattern.applyRemote(Map.of(), ignored -> false);
        assertEquals(72, DungeonText.seconds(side).orElseThrow());
    }

    @Test void croesusFollowsItsIcons(@TempDir Path folder) {
        start(folder);
        var other = icon(11, "The Catacombs", "Floor V", "No chests opened yet!");
        page("Croesus", icon(10, "The Catacombs", "Floor VII", "No chests opened yet!"), other);
        var values = game.kernel().services().get(Values.class);
        assertEquals(2L, values.get(Croesus.UNCLAIMED).orElseThrow());
        assertEquals("F7", mark(10).orElseThrow().text().orElseThrow());
        repaint(icon(10, "The Catacombs", "Floor VI", "Opened Chest: Wood"), other);
        assertEquals(1L, values.get(Croesus.UNCLAIMED).orElseThrow());
        assertEquals("F6", mark(10).orElseThrow().text().orElseThrow());
        assertEquals("F5", mark(11).orElseThrow().text().orElseThrow());
        TextPattern.applyRemote(Map.of(CroesusLore.UNOPENED.key(),
                new PatternOverride("Nothing opened", List.of("Nothing opened"))), ignored -> false);
        repaint(icon(10, "The Catacombs", "Floor VI", "Nothing opened"), other);
        assertEquals(1L, values.get(Croesus.UNCLAIMED).orElseThrow());
        assertTrue(mark(11).isEmpty(), "the unchanged icon no longer fits");
    }

    @Test void partyFinderFollowsItsIcons(@TempDir Path folder) {
        start(folder);
        String[] lore = {"Dungeon: The Catacombs", "Floor: Floor VII", " Ash: Mage (30)"};
        page("Party Finder", icon(10, "Ash's Party", lore), icon(11, "Bay's Party", lore));
        assertEquals("F7·", mark(10).orElseThrow().text().orElseThrow());
        repaint(icon(10, "Ash's Party", "Dungeon: Master Mode The Catacombs", "Floor: Floor III", " Ash: Mage (30)"),
                icon(11, "Bay's Party", lore));
        assertEquals("M3·", mark(10).orElseThrow().text().orElseThrow());
        assertEquals("F7·", mark(11).orElseThrow().text().orElseThrow());
        TextPattern.applyRemote(Map.of(), PartyFinderPatterns.DUNGEON.key()::equals);
        repaint(icon(10, "Ash's Party", lore), icon(11, "Bay's Party", lore));
        assertTrue(mark(11).isEmpty());
    }

    @Test void keptSplitRowsLookLikeFreshOnes() {
        var past = new SplitHud.Row("Blood open", 24_500, 25_000, 24_500, 25_000);
        var next = new SplitHud.Row("Boss entry", 0, 10_300, 0, 65_300);
        for (long live = 0; live < 2_000; live += 100) {
            var row = new SplitHud.Row("Blood clear", live, 30_000, 0, 55_000);
            var table = new SplitHud.Table(List.of(past, row, next), 1, 65_300);
            String details = table.card(true).toString();
            String card = table.card(false).toString();
            for (var one : List.of(past, row, next)) assertTrue(details.contains(one.detail().toString()));
            assertTrue(card.contains(past.compact(false).toString()));
            assertTrue(card.contains(row.compact(true).toString()));
        }
    }

    @Test void numbersReadAsBefore() {
        for (double lag : new double[] {-12.3, -1, -.1, 0, .1, .3, 1, 9.9, 123.4}) {
            assertEquals(String.format(Locale.ROOT, "%+.1f", lag), SplitTime.signed(Math.round(lag * 10) * 100, false, "-"));
        }
        for (String name : List.of("Stone", "", "§a✪ Stone", "✪✪", "1 Stone ✪", "Élan")) {
            assertEquals(TerminalMenu.PREFIX.compiled().matcher(name).replaceFirst(""), TerminalMenu.clean(name));
        }
        assertFalse(new TitleMatch(OrderPatterns.TITLE).test("Chest"));
        assertTrue(new TitleMatch(OrderPatterns.TITLE).test("Click in order!"));
    }
}
