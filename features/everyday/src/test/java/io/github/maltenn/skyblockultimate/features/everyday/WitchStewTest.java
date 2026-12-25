package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WitchStewTest {
    private static final String EATEN = "§aYou've already eaten this stew!";
    private static final String READY = "§eClick to give ingredients!";
    private static final long NOW = 100_000_000_000L;
    @TempDir Path folder;
    private ReplayHarness game;
    private ValuePublisher<SackStock> sacks;

    @BeforeEach void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(NOW),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.prices().name("WARMED_FLAKES", "Warmed Flakes").name("MOSS", "Moss").name("ROOT", "Root");
        sacks = game.session().values().publish(SackStock.STOCK);
        warp("mini1", "hub");
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void warp(String server, String mode) {
        game.warp(server, mode, "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(2);
    }

    private static SlotItem slot(int index, String type, String... lore) {
        return new SlotItem(index, type, null, 1, GameText.of("Stew " + index), Arrays.stream(lore).map(GameText::of).toList());
    }

    private static SlotItem stew(int index, String... lore) {
        return slot(index, "minecraft:player_head", lore);
    }

    private static SlotItem needs(int index, String... items) {
        var lore = new ArrayList<>(List.of("§7A warm stew.", "", "§7Requires:"));
        lore.addAll(List.of(items));
        lore.addAll(List.of("", "§cNot enough!"));
        return stew(index, lore.toArray(String[]::new));
    }

    private void open(SlotItem... slots) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Witches Stew"), 54));
        game.accept(new Facts.MenuContents(1, List.of(slots)));
    }

    private void sack(Object... namesAndAmounts) {
        var entries = new ArrayList<SackStock.Entry>();
        for (int i = 0; i < namesAndAmounts.length; i += 2) {
            entries.add(new SackStock.Entry((String) namesAndAmounts[i], Optional.empty(),
                    ((Number) namesAndAmounts[i + 1]).longValue(), true, NOW - 1000));
        }
        sacks.set(new SackStock(entries));
    }

    private void carry(String id, String name, int count) {
        Map<Integer, SkyblockItem> slots = new HashMap<>();
        if (count > 0) slots.put(1, ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), name, List.of(), count).orElseThrow());
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    private Menu menu() {
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    /** The panel's text without spaces; empty when there is none. Fails when it is wider than 120 pixels. */
    private String panel() {
        var panels = game.services().menuPanels();
        panels.update(new MenuContents(Optional.of(menu()), List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        assertTrue(panels.naturalWidth() <= 120, panels.naturalWidth() + " wide");
        if (panels.naturalWidth() == 0) return "";
        var canvas = new TextCanvas(20, 80);
        panels.drawList().replay(canvas);
        return canvas.toString().replaceAll("[ .#]", "");
    }

    private Optional<SlotDecoration> mark(int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu().item(slot).orElseThrow(), menu());
    }

    private Long value(ValueKey<Long> key) {
        return game.session().values().get(key).orElse(null);
    }

    @Test void twoStewsSharingAnIngredientAddUp() {
        sack("Warmed Flakes", 10);
        carry("WARMED_FLAKES", "Warmed Flakes", 20);
        open(needs(10, "§fWarmed Flakes §8x64"), needs(11, "Warmed Flakes x64"), stew(12, "Requires:", "Moss x5", "", EATEN));
        String text = panel();
        assertTrue(text.contains("Stewseaten1/3"), text);
        assertTrue(text.contains("30/128"), text);
        assertFalse(text.contains("Moss"), text);
        assertEquals(1L, value(WitchStew.EATEN));
        assertEquals(0L, value(WitchStew.READY));
        assertEquals(1L, value(WitchStew.MISSING));
    }

    @Test void readsEveryRequirementLineAndThousands() {
        sack("Warmed Flakes", 1000, "Moss", 5, "Root", 0);
        carry("", "", 0);
        open(stew(10, "Requires:", "Moss x5", "Warmed Flakes x1,024", "Root x2", READY));
        String text = panel();
        assertTrue(text.contains("1,000/1,024"), text);
        assertTrue(text.indexOf("WarmedFlakes") < text.indexOf("Root"), "largest gap first: " + text);
        assertTrue(text.indexOf("Root") < text.indexOf("Moss"), "what you have comes last: " + text);
        assertTrue(text.contains("Moss5/5"), text);
        assertTrue(text.contains("Readytogive1"), text);
        assertFalse(text.contains("Click"), text);
        assertEquals(2L, value(WitchStew.MISSING));
    }

    @Test void statusWithoutABlankLineIsNoIngredient() {
        sack("Moss", 1);
        carry("", "", 0);
        open(stew(10, "Requires:", "Moss x5", "Some unknown status"));
        assertFalse(panel().contains("Some"), panel());
        assertEquals(1L, value(WitchStew.MISSING));
    }

    @Test void marksEachStatus() {
        open(stew(10, "Requires:", "Moss x5", "", EATEN), stew(11, "Requires:", "Moss x5", "", READY), needs(12, "Moss x5"),
                slot(13, "minecraft:paper", EATEN), stew(14, "Just a head"));
        assertEquals(Optional.of("✔"), mark(10).orElseThrow().text());
        assertTrue(mark(11).orElseThrow().highlight().isPresent());
        assertNotEquals(mark(10), mark(11));
        for (int slot : List.of(12, 13, 14)) assertTrue(mark(slot).isEmpty(), "slot " + slot);
        assertEquals(1L, value(WitchStew.EATEN));
        assertEquals(1L, value(WitchStew.READY));
        game.kernel().settings().set(WitchStew.MARKS, false);
        assertTrue(mark(10).isEmpty());
    }

    @Test void unknownSacksAreNotZero() {
        open(needs(10, "Moss x64"));
        assertTrue(panel().contains("Moss×64"), panel());
        assertTrue(panel().contains("Openyoursacksonce"), panel());
        assertNull(value(WitchStew.MISSING));
        carry("MOSS", "Moss", 12);
        assertTrue(panel().contains("Moss12+/64"), panel());
        assertNull(value(WitchStew.MISSING));
        // Enough in the inventory alone: the sacks no longer matter.
        carry("MOSS", "Moss", 64);
        assertTrue(panel().contains("Moss64/64"), panel());
        assertFalse(panel().contains("notread"), panel());
        assertEquals(0L, value(WitchStew.MISSING));
    }

    @Test void givenIngredientsLeaveTheCountWhileTheMenuIsOpen() {
        sack("Moss", 0);
        var held = new ArrayList<SkyblockItem>();
        game.services().setInventory(match -> held.stream().anyMatch(match));
        held.add(ItemReader.read(ItemReader.parseJson("{\"id\":\"SKYBLOCK_MENU\"}"), "SkyBlock Menu", List.of(), 1).orElseThrow());
        held.add(ItemReader.read(ItemReader.parseJson("{\"id\":\"MOSS\"}"), "Moss", List.of(), 5).orElseThrow());
        open(needs(10, "Moss x5"), needs(11, "Moss x5"));
        assertTrue(panel().contains("Moss5/10"), panel());
        // No snapshot is sent before the menu closes, and the slots may follow the menu a moment later.
        game.accept(new Facts.MenuContents(1, List.of(stew(10, EATEN), needs(11, "Moss x5"))));
        held.removeLast();
        game.ticks(10);
        assertTrue(panel().contains("Moss0/5"), panel());
        assertEquals(1L, value(WitchStew.MISSING));
    }

    @Test void roundedAndOldSacksAreRough() {
        carry("", "", 0);
        for (var entry : List.of(new SackStock.Entry("Moss", Optional.of("MOSS"), 1100, false, NOW - 1000),
                new SackStock.Entry("Moss", Optional.of("MOSS"), 1100, true, NOW - 25 * 3_600_000L))) {
            sacks.set(new SackStock(List.of(entry)));
            open(needs(10, "Moss x1,000"));
            assertTrue(panel().contains("~1,100/1,000"), panel());
            assertNull(value(WitchStew.MISSING));
        }
    }

    @Test void unmatchedAndUnreadableIngredientsStay() {
        carry("", "", 0);
        open(needs(10, "Mystery Herb x7", "A whole pumpkin"));
        String text = panel();
        assertTrue(text.contains("MysteryHerb×7"), text);
        assertTrue(text.contains("Awholepumpkin"), text);
        assertFalse(text.contains("Openyoursacksonce"), text);
        assertNull(value(WitchStew.MISSING));
    }

    @Test void longNamesAndListsFitBesideTheMenu() {
        sack("Moss", 5);
        carry("", "", 0);
        game.kernel().settings().set(WitchStew.ROWS, 2L);
        open(needs(10, "Enchanted Extraordinarily Long Mushroom Block x1,234,567", "Moss x9", "Root x3", "Bark x3"));
        String text = panel();
        assertTrue(text.contains("Moss5/9"), text);
        assertTrue(text.contains("+2more"), text);
        game.kernel().settings().set(WitchStew.ROWS, 30L);
        assertTrue(panel().contains("×1,235k"), panel());
        game.kernel().settings().set(WitchStew.PANEL, false);
        assertEquals("", panel());
    }

    @Test void lateContentsAndChangesAreFollowed() {
        sack("Moss", 0);
        carry("", "", 0);
        game.accept(new Facts.MenuOpened(1, GameText.of("Witches Stew"), 54));
        assertEquals("", panel());
        assertNull(value(WitchStew.EATEN));
        game.accept(new Facts.MenuContents(1, List.of(needs(10, "Moss x5"))));
        assertTrue(panel().contains("Moss0/5"), panel());
        sack("Moss", 5);
        assertTrue(panel().contains("Moss5/5"), panel());
        game.accept(new Facts.MenuContents(1, List.of(stew(10, EATEN))));
        assertEquals("Allstewseaten", panel().strip());
        assertEquals(1L, value(WitchStew.EATEN));
        assertEquals(0L, value(WitchStew.MISSING));
        game.accept(new Facts.MenuClosed(1));
        assertNull(value(WitchStew.EATEN));
        assertNull(value(WitchStew.READY));
        assertNull(value(WitchStew.MISSING));
    }

    @Test void onlyThisMenuInTheHub() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Witches Stew Shop"), 54));
        game.accept(new Facts.MenuContents(1, List.of(stew(10, EATEN))));
        assertNull(value(WitchStew.EATEN));
        assertTrue(mark(10).isEmpty());
        game.accept(new Facts.MenuClosed(1));
        warp("mini2", "dynamic");
        open(stew(10, EATEN));
        assertNull(value(WitchStew.EATEN));
        assertTrue(mark(10).isEmpty());
    }

    @Test void aWarpForgetsTheMenuAndSaysNothing() {
        sack("Moss", 1);
        carry("", "", 0);
        open(needs(10, "Moss x5"));
        assertEquals(1L, value(WitchStew.MISSING));
        game.accept(new Facts.MenuClosed(1));
        warp("mini2", "hub");
        assertNull(value(WitchStew.MISSING));
        open(needs(10, "Moss x5"));
        assertTrue(panel().contains("Moss1+/5"), "the inventory is not read yet: " + panel());
        carry("MOSS", "Moss", 2);
        assertTrue(panel().contains("Moss3/5"), panel());
        assertEquals(List.of(), game.said());
    }
}
