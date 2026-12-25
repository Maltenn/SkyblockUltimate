package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.AnvilPlanTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class AnvilHelperTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private SkyblockState state;
    private final List<Map<String, Object>> ready = new ArrayList<>(), wasted = new ArrayList<>();
    private final SkyblockItem four = book("sharpness", 4);
    private final SkyblockItem three = book("sharpness", 3);

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        state = game.kernel().services().get(SkyblockState.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("items.anvil_ready"), ready::add);
        game.services().triggers().listen(Id.of("items.anvil_wasted"), wasted::add);
        game.accept(new Facts.MenuOpened(1, GameText.of("Anvil"), 54));
    }

    @AfterEach
    void errors() {
        assertEquals(List.of(), game.errors());
    }

    private void prices() {
        game.prices().bazaar("ENCHANTMENT_SHARPNESS_4", 600000, 1)
                .bazaar("ENCHANTMENT_SHARPNESS_5", 1500000, 1);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
    }

    private String show(SkyblockItem left, SkyblockItem right, SkyblockItem... preview) {
        var items = new TreeMap<Integer, SkyblockItem>();
        if (left != null) items.put(29, left);
        if (right != null) items.put(33, right);
        if (preview.length > 0) items.put(13, preview[0]);
        var slots = new ArrayList<SlotItem>();
        items.forEach((slot, item) -> slots.add(new SlotItem(slot, "minecraft:enchanted_book", item.id(),
                1, GameText.of(item.name()), item.lore().stream().map(GameText::of).toList())));
        slots.add(new SlotItem(22, "minecraft:anvil", null, 1, GameText.of("Combine"),
                List.of(GameText.of("140 XP Levels"))));
        game.accept(new Facts.MenuContents(1, slots));
        game.services().menuPanels().update(new MenuContents(state.menu(), List.copyOf(items.values())),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(100, 50);
        game.services().menuPanels().drawList().replay(canvas);
        return canvas.toString();
    }

    private Optional<SlotDecoration> mark(SkyblockItem item) {
        return game.services().slotOverlays().playerSlotDecoration(3, Optional.of(item), SlotSurface.INVENTORY);
    }

    private List<TooltipLine> lines(SkyblockItem item) {
        return game.services().tooltips().lines(item).stream().filter(l -> l.text().startsWith("Anvil: ")).toList();
    }

    @Test
    void withPrices() {
        prices();
        String card = show(four, four);
        for (String row : List.of("Expected", "Sharpness IV + IV → V", "Cost 140 levels", "Combining: +300k coins")) {
            assertTrue(card.contains(row), card);
        }
        assertEquals(300000L, values.get(AnvilHelper.CHANGE).orElseThrow());
    }

    @Test
    void withoutPricesThenRefresh() {
        assertFalse(show(four, four).contains("Combining"));
        assertTrue(values.get(AnvilHelper.CHANGE).isEmpty());
        prices();
        assertTrue(show(four, four).contains("Combining: +300k coins"));
        assertEquals(1, ready.size());
    }

    @Test
    void previewWins() {
        String card = show(four, four, book("sharpness", 6));
        assertTrue(card.contains("Preview") && card.contains("IV + IV → VI"), card);
        assertTrue(values.get(AnvilHelper.PREVIEW).orElseThrow());
    }

    @Test
    void inventoryOnly() {
        show(four, null);
        var mark = mark(four).orElseThrow();
        assertEquals(0x8056DF94, mark.highlight().orElseThrow());
        assertEquals("+1", mark.text().orElseThrow());
        assertTrue(mark(three).isEmpty());
        assertTrue(game.services().slotOverlays().playerSlotDecoration(3, Optional.of(four), SlotSurface.HOTBAR).isEmpty());
        show(book("ultimate_wise", 5), null);
        var legion = book("ultimate_legion", 1);
        assertEquals(0x80FFAC42, mark(legion).orElseThrow().highlight().orElseThrow());
        assertEquals(List.of(new TooltipLine("Anvil: Ultimate Wise V replaced by Legion I", TooltipLine.YELLOW)),
                lines(legion));
    }

    @Test
    void rightSideRaisesSword() {
        show(null, four);
        assertEquals(0x8056DF94, mark(item("SWORD", "sharpness", 3)).orElseThrow().highlight().orElseThrow());
    }

    @Test
    void hover() {
        show(four, null);
        assertEquals(List.of(new TooltipLine("Anvil: Sharpness IV + IV → V", TooltipLine.GREEN)), lines(four));
        assertTrue(lines(three).isEmpty());
    }

    @Test
    void bothSidesClearHints() {
        show(four, null);
        show(four, four);
        assertTrue(mark(four).isEmpty());
        assertTrue(lines(four).isEmpty());
    }

    @Test
    void valuesUntilClose() {
        prices();
        show(four, four);
        assertEquals("Enchanted Book", values.get(AnvilHelper.LEFT).orElseThrow());
        assertEquals("Enchanted Book", values.get(AnvilHelper.RIGHT).orElseThrow());
        assertEquals("Sharpness IV + IV → V", values.get(AnvilHelper.RESULT).orElseThrow());
        assertTrue(values.get(AnvilHelper.USEFUL).orElseThrow());
        assertFalse(values.get(AnvilHelper.WARNING).orElseThrow());
        assertFalse(values.get(AnvilHelper.PREVIEW).orElseThrow());
        assertEquals(140L, values.get(AnvilHelper.COST).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        for (var key : List.of(AnvilHelper.LEFT, AnvilHelper.RIGHT, AnvilHelper.RESULT, AnvilHelper.USEFUL,
                AnvilHelper.WARNING, AnvilHelper.PREVIEW, AnvilHelper.COST, AnvilHelper.CHANGE)) {
            assertTrue(values.get(key).isEmpty());
        }
    }

    @Test
    void oncePerPair() {
        show(four, four);
        show(four, four);
        show(four, three);
        show(four, four);
        assertEquals(2, ready.size());
        assertEquals(Map.of("result", "Sharpness IV + IV → V", "useful", true, "warning", false,
                "cost_levels", 140L), ready.getFirst());
    }

    @Test
    void wastedFields() {
        show(four, three);
        show(four, three);
        assertEquals(List.of(Map.of("enchant", "sharpness", "kind", "keep_wasted")), wasted);
    }

    @Test
    void switches() {
        show(four, null);
        settings.set(AnvilHelper.TINT, false);
        assertTrue(mark(four).isEmpty());
        assertFalse(lines(four).isEmpty());
        settings.set(AnvilHelper.TOOLTIP, false);
        assertTrue(lines(four).isEmpty());
        prices();
        show(four, four);
        settings.set(AnvilHelper.VALUE, false);
        assertFalse(show(four, four).contains("Combining: +300k coins"));
        settings.set(AnvilHelper.PANEL, false);
        assertFalse(show(four, four).contains("Expected"));
    }

    @Test
    void otherMenu() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Chest"), 54));
        assertFalse(show(four, four).contains("Expected"));
        assertTrue(ready.isEmpty());
        assertTrue(values.get(AnvilHelper.LEFT).isEmpty());
    }
}
