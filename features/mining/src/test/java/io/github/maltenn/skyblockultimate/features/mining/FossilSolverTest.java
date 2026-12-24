package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FossilSolverTest {
    private static final String PROFILE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private final List<Map<String, Object>> found = new ArrayList<>(), lost = new ArrayList<>();
    private final FossilShapes.Fossil tusk = FossilShapes.ALL.getFirst();
    private final long place = tusk.places()[12];
    private ReplayHarness replay;
    private Values values;
    private int window;

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        replay.warp("mini12B", MiningTab.DWARVEN_MINES, "Apple", PROFILE);
        values = replay.kernel().services().get(Values.class);
        replay.services().triggers().listen(FossilSolver.FOUND, found::add);
        replay.services().triggers().listen(FossilSolver.LOST, lost::add);
        replay.prices().name("TUSK_FOSSIL", "Tusk Fossil").lowestBin("TUSK_FOSSIL", 1_200_000);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    private static List<SlotItem> tiles(long place, int size, long dug, int charges) {
        var items = new ArrayList<SlotItem>();
        String progress = String.format(java.util.Locale.ROOT, "%.1f%%", 100.0 * Long.bitCount(place & dug) / size);
        for (int slot = 0; slot < 54; slot++) {
            boolean open = (dug >> slot & 1) != 0, fossil = (place >> slot & 1) != 0;
            items.add(new SlotItem(slot, "minecraft:" + (!open ? "brown" : fossil ? "white" : "black")
                    + "_stained_glass_pane", null, 1, GameText.of(open ? "Dug" : "Dirt"),
                    List.of(GameText.of("Fossil Excavation Progress: " + progress), GameText.EMPTY,
                            GameText.of("Chisel Charges Remaining: " + charges))));
        }
        return items;
    }

    private void open(String title) {
        replay.accept(new Facts.MenuOpened(++window, GameText.of(title), 54));
    }

    private void show(List<SlotItem> items) {
        replay.accept(new Facts.MenuContents(window, items));
    }

    private void show(long dug, int charges) { show(tiles(place, tusk.tiles(), dug, charges)); }

    private List<Integer> marked(SlotDecoration mark) {
        var menu = replay.kernel().services().get(SkyblockState.class).menu().orElse(null);
        var result = new ArrayList<Integer>();
        if (menu != null) for (var item : menu.items()) {
            if (replay.services().slotOverlays().menuSlotDecoration(item, menu).filter(mark::equals).isPresent()) result.add(item.slot());
        }
        return result;
    }

    private String card() {
        var menu = replay.kernel().services().get(SkyblockState.class).menu();
        var panels = replay.services().menuPanels();
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var lines = new java.util.TreeMap<Float, String>();
        panels.drawList().replay(new Painter() {
            public void text(String s, float x, float y, TextStyle style, int color, TextShadow shadow) {
                lines.merge(y, s.strip(), (a, b) -> a + " " + b);
            }
            public void fillRect(float x, float y, float w, float h, float radius, int color) {}
            public void strokeRect(float x, float y, float w, float h, float line, float radius, int color) {}
            public void item(String id, float x, float y, float size) {}
            public void pushClip(float x, float y, float w, float h) {}
            public void popClip() {}
            public void pushTransform(float x, float y, float scale) {}
            public void popTransform() {}
        });
        return String.join("\n", lines.values());
    }

    private void nothing() {
        assertEquals(List.of(), marked(FossilSolver.BEST));
        assertFalse(card().contains("Fossil"), card());
        assertTrue(values.get(FossilSolver.SLOT).isEmpty());
        assertTrue(values.get(FossilSolver.PLACES).isEmpty());
    }

    private int best() {
        var one = marked(FossilSolver.BEST);
        assertEquals(1, one.size(), "exactly one best tile");
        assertEquals((long) one.getFirst(), values.get(FossilSolver.SLOT).orElseThrow());
        return one.getFirst();
    }

    @Test
    void aWholeDigByTheMarks() {
        open("Fossil Excavator");
        nothing();
        long dug = 0;
        int charges = 18;
        show(dug, charges);
        assertEquals("""
                Fossil
                Tusk 17% 1.2M
                Webbed 17%
                Clubbed 17%
                +3 more
                Charges 18 need 8
                Finish 100%""", card());
        assertEquals(204L, values.get(FossilSolver.PLACES).orElseThrow());
        while ((place & ~dug) != 0) {
            int next = best();
            show(dug, charges); // the same board again: the mark stays
            assertEquals(next, best());
            for (int sure : marked(FossilSolver.CERTAIN)) assertTrue((place >> sure & 1) != 0);
            assertTrue(charges > 0);
            dug |= 1L << next;
            show(dug, --charges);
            if ((place & dug) != 0 && (place & ~dug) != 0) {
                assertEquals("Tusk", values.get(FossilSolver.FOSSIL).orElseThrow());
                assertTrue(card().startsWith("Fossil\nTusk 1.2M\nCharges"), card());
            }
        }
        nothing(); // finished
        assertEquals(1, found.size());
        assertEquals("Tusk", found.getFirst().get("fossil"));
        assertEquals(List.of(), lost);
    }

    @Test
    void saysWhenItCannotBeFinished() {
        open("Fossil Excavator");
        show(0, 8);
        assertTrue(card().contains("Finish 1%"), card());
        int miss = java.util.stream.IntStream.range(0, 54).filter(i -> (place >> i & 1) == 0).findFirst().orElseThrow();
        show(1L << miss, 7);
        assertEquals(List.of(), marked(FossilSolver.BEST));
        assertTrue(card().contains("Charges 7") && card().contains("Finish Not possible"), card());
        assertEquals(0L, values.get(FossilSolver.FINISH).orElseThrow());
        assertEquals(List.of(Map.of("charges", 7L, "needed", 8L)), lost);
        show(1L << miss, 7);
        assertEquals(1, lost.size());
    }

    @Test
    void reopenedMenuAndWarp() {
        open("Fossil Excavator");
        show(0, 18);
        long dug = Long.lowestOneBit(place);
        show(dug, 17);
        int next = best();
        assertEquals(1, found.size());
        replay.accept(new Facts.MenuClosed(window));
        nothing();
        open("Fossil Excavator");
        nothing();
        show(dug, 17);
        assertEquals(next, best());
        assertEquals(1, found.size(), "the same dig is not news");
        replay.accept(new Facts.MenuClosed(window));
        replay.warp("mini44C", MiningTab.DWARVEN_MINES, "Apple", PROFILE);
        nothing();
        open("Fossil Excavator");
        show(dug, 17);
        assertEquals(next, best());
        assertEquals(1, found.size(), "nor after a warp");
        replay.accept(new Facts.MenuClosed(window));
        replay.warp("mini1A", "hub", "Apple", PROFILE);
        open("Fossil Excavator");
        show(dug, 17);
        nothing();
    }

    @Test
    void unknownShapesAndGarbageStayQuiet() {
        open("Fossil Excavator");
        // A shape of nine tiles does not exist here.
        show(tiles(place, 9, Long.lowestOneBit(place), 17));
        assertEquals(List.of(), marked(FossilSolver.BEST));
        assertEquals("Fossil\nNo known fossil fits", card());
        assertTrue(values.get(FossilSolver.SLOT).isEmpty());
        // Opposite corners.
        show(tiles(1L | 1L << 53, 8, 1L | 1L << 53, 9));
        assertEquals("Fossil\nNo known fossil fits", card());
        show(List.of());
        nothing();
        show(List.of(new SlotItem(13, "minecraft:stone", null, 1, GameText.of("Chisel"),
                List.of(GameText.of("Chisel Charges Remaining: many"), GameText.of("Fossil Excavation Progress: ?%")))));
        nothing();
        var ready = new ArrayList<>(tiles(0, 8, 0, 12));
        ready.set(31, new SlotItem(31, "minecraft:lime_terracotta", null, 1, GameText.of("Start Excavator"), List.of()));
        show(ready);
        nothing();
        show(0, 0);
        nothing();
        open("Fossil Excavators");
        show(0, 18);
        nothing();
        replay.accept(new Facts.MenuOpened(++window, GameText.of("Fossil Excavator"), 27));
        show(tiles(0, 8, 0, 12).subList(0, 27));
        nothing();
    }

    @Test
    void settingsChangeTheLookAtOnce() {
        var settings = replay.kernel().services().get(Settings.class);
        open("Fossil Excavator");
        show(Long.lowestOneBit(place), 17);
        assertEquals(List.of(), marked(FossilSolver.GOOD));
        settings.set(FossilSolver.SHADE, true);
        assertFalse(marked(FossilSolver.GOOD).isEmpty());
        best();
        settings.set(FossilSolver.PANEL, false);
        assertEquals("", card());
        best();
    }

    /** The colours of the panes without a tooltip: brown is dirt, white fossil, black empty. */
    private String hidden() {
        var menu = replay.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var colours = new java.util.TreeSet<String>();
        for (var item : menu.items()) {
            String path = item.itemId().substring("minecraft:".length());
            if (replay.services().tooltips().hideMenuTooltip(menu, item.slot(), path)) colours.add(path.split("_")[0]);
        }
        return String.join(" ", colours);
    }

    private long oneFossilOneEmpty() {
        return Long.lowestOneBit(place) | Long.lowestOneBit(~place);
    }

    @Test
    void tooltipsHideOnlyWhatTheSwitchesSay() {
        var settings = replay.kernel().services().get(Settings.class);
        open("Fossil Excavator");
        show(oneFossilOneEmpty(), 16);
        assertEquals("", hidden());
        assertFalse(card().contains("Progress"), card());
        settings.set(FossilSolver.HIDE_DIRT, true);
        assertEquals("brown", hidden());
        assertTrue(card().contains("Charges 16") && card().contains("Progress 12.5%"), card());
        settings.set(FossilSolver.HIDE_TILES, true);
        assertEquals("black brown white", hidden());
        settings.set(FossilSolver.HIDE_DIRT, false);
        assertEquals("black brown white", hidden());

        var menu = replay.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var tips = replay.services().tooltips();
        assertFalse(tips.hideMenuTooltip(menu, 54, "brown_stained_glass_pane"), "the player's own slots");
        assertFalse(tips.hideMenuTooltip(menu, 60, "brown_stained_glass_pane"), "the player's own slots");
        assertFalse(tips.hideMenuTooltip(menu, 20, "paper"), "an item that is no tile");

        settings.set(FossilSolver.HIDE_TILES, false);
        assertEquals("", hidden());
    }

    @Test
    void tooltipsStayOutsideADig() {
        var settings = replay.kernel().services().get(Settings.class);
        settings.set(FossilSolver.HIDE_DIRT, true);
        settings.set(FossilSolver.HIDE_TILES, true);
        open("Fossil Excavator");
        var ready = new ArrayList<>(tiles(0, 8, 0, 12));
        ready.set(31, new SlotItem(31, "minecraft:lime_terracotta", null, 1, GameText.of("Start Excavator"), List.of()));
        show(ready);
        assertEquals("", hidden(), "start screen");
        show(oneFossilOneEmpty(), 16);
        assertEquals("black brown white", hidden());
        show(oneFossilOneEmpty(), 0);
        assertEquals("", hidden(), "charges gone");
        show(place, 5);
        assertEquals("", hidden(), "fossil out");
        show(oneFossilOneEmpty(), 16);
        assertEquals("black brown white", hidden());
        replay.accept(new Facts.MenuClosed(window));
        open("Bazaar");
        show(oneFossilOneEmpty(), 16);
        assertEquals("", hidden(), "another menu of 54 slots");
    }

    @Test
    void tooltipsStayWhileTheCardDoesNotTellTheCharges() {
        var settings = replay.kernel().services().get(Settings.class);
        settings.set(FossilSolver.HIDE_TILES, true);
        settings.set(FossilSolver.PANEL, false);
        open("Fossil Excavator");
        show(oneFossilOneEmpty(), 16);
        assertEquals("", hidden(), "card off");
        settings.set(FossilSolver.PANEL, true);
        assertEquals("black brown white", hidden());
        show(tiles(1L | 1L << 53, 8, 1L | 1L << 53, 9));
        assertEquals("Fossil\nNo known fossil fits", card());
        assertEquals("", hidden(), "a card without charges");
        show(oneFossilOneEmpty(), 16);
        assertEquals("black brown white", hidden());
        settings.set(Setting.toggle("mining.fossil_solver.enabled", true), false);
        replay.kernel().features().refresh();
        assertEquals("", hidden(), "solver off");
    }

    @Test
    void smallChancesAreNotCalledNone() {
        assertEquals("1%", FossilSolver.percent(0.0001));
        assertEquals("99%", FossilSolver.percent(0.9999));
        assertEquals("100%", FossilSolver.percent(1));
        assertEquals(Optional.empty(), FossilBoard.read(new io.github.maltenn.skyblockultimate.api.skyblock.Menu(
                "unknown", "Fossil Excavator", Optional.empty(), 54, List.of())));
    }

    @Test
    void theLastTileIsNeverALostDig() {
        open("Fossil Excavator");
        long last = Long.lowestOneBit(place);
        show(place & ~last, 3);
        assertEquals(1, marked(FossilSolver.BEST).size());
        // The tile is out, its progress line one dig behind.
        var items = new ArrayList<SlotItem>();
        var behind = tiles(place, tusk.tiles(), place & ~last, 2);
        var after = tiles(place, tusk.tiles(), place, 2);
        for (int i = 0; i < 54; i++) items.add(new SlotItem(i, after.get(i).itemId(), null, 1, after.get(i).name(), behind.get(i).lore()));
        show(items);
        nothing();
        assertEquals(List.of(), lost);
    }

    private String tooltip(int slot) {
        var menu = replay.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return replay.services().tooltips().menuLines(menu, menu.item(slot).orElseThrow()).stream()
                .map(line -> line.line().text()).filter(text -> text.contains("ossil")).findFirst().orElse("");
    }

    @Test
    void everyTileTellsItsChance() {
        open("Fossil Excavator");
        long first = Long.lowestOneBit(place);
        show(first, 17);
        assertEquals("", tooltip(Long.numberOfTrailingZeros(first)), "it is already dug");
        assertTrue(tooltip(best()).endsWith("% fossil"), tooltip(best()));
        assertEquals("No fossil here", tooltip(53));
        replay.kernel().services().get(Settings.class).set(FossilSolver.TILE_CHANCE, false);
        assertEquals("", tooltip(best()));
    }

    private void carry(int scrap) {
        var slots = new java.util.HashMap<Integer, io.github.maltenn.skyblockultimate.api.item.SkyblockItem>();
        if (scrap > 0) slots.put(3, new io.github.maltenn.skyblockultimate.api.item.SkyblockItem("SUSPICIOUS_SCRAP",
                Optional.empty(), "Suspicious Scrap", List.of(), scrap, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
        replay.kernel().events().post(new io.github.maltenn.skyblockultimate.api.item.InventorySnapshot(slots));
    }

    private String button() {
        var menu = replay.kernel().services().get(SkyblockState.class).menu();
        return replay.services().menuButtons().buttons(menu).stream()
                .filter(b -> b.id().endsWith("fossil_scrap")).map(b -> b.label() + ": " + b.command())
                .collect(java.util.stream.Collectors.joining());
    }

    @Test
    void aButtonBringsScrapOnlyWhenNoneIsCarried() {
        open("Fossil Excavator");
        assertEquals("", button(), "the inventory is not read yet");
        carry(2);
        assertEquals("", button());
        carry(0);
        assertEquals("Take 16 scrap: gfs SUSPICIOUS_SCRAP 16", button());
        var stock = values.publish(SackStock.STOCK);
        stock.set(new SackStock(List.of(new SackStock.Entry("Suspicious Scrap", Optional.of("SUSPICIOUS_SCRAP"), 5, true, 0, ""))));
        assertEquals("Take 5 scrap: gfs SUSPICIOUS_SCRAP 5", button());
        stock.set(new SackStock(List.of(new SackStock.Entry("Suspicious Scrap", Optional.of("SUSPICIOUS_SCRAP"), 0, true, 0, ""))));
        assertEquals("Scrap at the Bazaar: bz Suspicious Scrap", button());
        replay.prices().valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        assertEquals("", button());
        stock.clear();
        show(0, 18);
        assertEquals("", button(), "a dig is running");
        replay.accept(new Facts.MenuClosed(window));
        assertEquals("", button());
    }
}
