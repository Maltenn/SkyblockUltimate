package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class CoralFishTest {
    private static final String TITLE = "(1/5) Fish Family";

    private ReplayHarness game;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("items.coral_fish"))).toList()));
        for (String name : List.of("Nope", "Cluck", "Herring", "Experiment", "Shrimp")) {
            game.prices().name(name.toUpperCase(Locale.ROOT) + "_THE_FISH", name + " the Fish");
        }
        game.prices().lowestBin("HERRING_THE_FISH", 1_200_000).lowestBin("CLUCK_THE_FISH", 45_000)
                .lowestBin("EXPERIMENT_THE_FISH", 123_400_000);
        warp("foraging_2");
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.said().isEmpty(), game.said().toString());
    }

    private void warp(String mode) {
        game.warp("mini1", mode, "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(2);
    }

    private static SlotItem slot(int index, String item, String name, String... lore) {
        return new SlotItem(index, "minecraft:" + item, null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private static SlotItem overview(int shown, int total) {
        return slot(4, "cod", "§dFish Family", "§7Show Coral your fish.", "", "§7Fish Shown: §a" + shown + "§7/§a" + total);
    }

    private static SlotItem gone(int index, String name) {
        return slot(index, "gray_dye", "§c" + name);
    }

    private void open(String title, SlotItem... slots) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        if (slots.length > 0) fill(slots);
    }

    private void fill(SlotItem... slots) {
        game.accept(new Facts.MenuContents(1, List.of(slots)));
    }

    /** One of five shown; Nope has no price. */
    private void family() {
        open(TITLE, overview(1, 5), slot(10, "player_head", "§aShrimp the Fish"), gone(11, "Nope the Fish"),
                gone(12, "Herring the Fish"), gone(13, "Experiment the Fish"), gone(14, "Cluck the Fish"),
                slot(49, "barrier", "Close"));
    }

    /** In the narrowest place beside a menu: a value stays whole, a long name may lose its end. */
    private String draw() {
        var panels = game.services().menuPanels();
        panels.update(new MenuContents(game.kernel().services().get(SkyblockState.class).menu(), List.of()),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()), 120);
        var canvas = new TextCanvas(120, 300);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private Set<PanelPart> parts() {
        draw();
        var parts = new LinkedHashSet<PanelPart>();
        for (int y = 0; y < 300; y++) game.services().menuPanels().partAt(60, y).ifPresent(parts::add);
        return parts;
    }

    private static void inOrder(String text, String... words) {
        int at = -1;
        for (String word : words) {
            int next = text.indexOf(word, at + 1);
            assertTrue(next > at, word + " in\n" + text);
            at = next;
        }
    }

    private <T> Optional<T> value(io.github.maltenn.skyblockultimate.api.value.ValueKey<T> key) {
        return game.session().values().get(key);
    }

    private void nothing() {
        assertFalse(draw().contains("ish"), draw());
        assertTrue(value(CoralFish.MISSING).isEmpty());
        assertTrue(value(CoralFish.COST).isEmpty());
        assertTrue(value(CoralFish.CHEAPEST).isEmpty());
        assertTrue(value(CoralFish.CHEAPEST_PRICE).isEmpty());
    }

    private static SkyblockItem item(String id, String name) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), name, List.of(), 1).orElseThrow();
    }

    @Test
    void cheapestFirstUnpricedLastAndAPartialTotal() {
        family();
        String text = draw();
        inOrder(text, "1/5", "Cluck", "45k", "Herring", "1.2M", "Experi", "123.4M", "No price", "Nope", "At least");
        assertFalse(text.contains("Shrimp"), text);
        assertEquals(Optional.of(4L), value(CoralFish.MISSING));
        assertEquals(Optional.of(124_645_000L), value(CoralFish.COST));
        assertEquals(Optional.of("Cluck the Fish"), value(CoralFish.CHEAPEST));
        assertEquals(Optional.of(45_000L), value(CoralFish.CHEAPEST_PRICE));
        game.prices().lowestBin("NOPE_THE_FISH", 10);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        text = draw();
        inOrder(text, "Nope", "Cluck", "Total");
        assertFalse(text.contains("At least"), text);
        assertFalse(text.contains("No price"), text);
    }

    @Test
    void onlyAClickSearchesTheAuctionHouse() {
        family();
        var commands = parts().stream().map(p -> p.click().orElseThrow().command()).toList();
        assertEquals(List.of("ahs Cluck the Fish", "ahs Herring the Fish", "ahs Experiment the Fish", "ahs Nope the Fish"),
                commands);
        var tip = parts().iterator().next().tip().orElseThrow();
        assertTrue(tip.lore().contains("Lowest BIN: 45,000 coins"), tip.toString());
    }

    @Test
    void lateContentsAndAShownFishAreFollowed() {
        open(TITLE);
        nothing();
        fill(gone(12, "Herring the Fish"));
        nothing();
        fill(overview(3, 5), gone(12, "Herring the Fish"));
        inOrder(draw(), "3/5", "Herring", "1 not named here", "At least");
        assertEquals(Optional.of(2L), value(CoralFish.MISSING));
        family();
        // The overview still says 1/5 when the slot has already changed.
        fill(overview(1, 5), slot(10, "player_head", "Shrimp the Fish"), gone(11, "Nope the Fish"),
                gone(12, "Herring the Fish"), gone(13, "Experiment the Fish"), slot(14, "player_head", "Cluck the Fish"));
        inOrder(draw(), "2/5", "Herring", "Experi", "Nope");
        assertFalse(draw().contains("Cluck"), draw());
        assertEquals(Optional.of(3L), value(CoralFish.MISSING));
        assertEquals(Optional.of("Herring the Fish"), value(CoralFish.CHEAPEST));
    }

    @Test
    void ownedFishComeFirstAndCostNothing() {
        var held = new ArrayList<SkyblockItem>();
        game.services().setInventory(match -> held.stream().anyMatch(match));
        family();
        held.add(item("EXPERIMENT_THE_FISH", "§cExperiment the Fish"));
        game.kernel().events().post(new InventorySnapshot(Map.of(0, held.getFirst())));
        // The test supplies the storage.
        for (String feature : List.of("storage_preview", "storage")) {
            game.kernel().settings().set(Setting.toggle("items." + feature + ".enabled", true), false);
        }
        game.kernel().features().refresh();
        var storage = game.session().values().publish(StorageStock.STOCK);
        storage.set(new StorageStock(List.of(new StorageStock.Page("backpack", 3, 0, List.of(
                new StorageStock.Entry("NOPE_THE_FISH", Optional.empty(), "§cNope the Fish", 1, true),
                new StorageStock.Entry("COAL", Optional.empty(), "Coal", 1, false))))));
        String text = draw();
        inOrder(text, "Experim", "Owned", "Nope", "Owned", "Cluck", "Herring", "Total");
        assertFalse(text.contains("No price"), text);
        assertFalse(text.contains("At least"), text);
        assertEquals(Optional.of(4L), value(CoralFish.MISSING));
        assertEquals(Optional.of(1_245_000L), value(CoralFish.COST));
        var rows = List.copyOf(parts());
        assertTrue(rows.get(0).tip().orElseThrow().lore().contains("Inventory"));
        assertTrue(rows.get(1).tip().orElseThrow().lore().contains("Backpack 3"));
        assertTrue(rows.get(0).click().isEmpty());
        var chests = game.session().values().publish(IslandChestStock.STOCK);
        var corner = new io.github.maltenn.skyblockultimate.api.world.Vec3(0, 0, 0);
        chests.set(new IslandChestStock(List.of(new IslandChestStock.Chest(corner, corner, 26, 0,
                List.of(new IslandChestStock.Entry("CLUCK_THE_FISH", "Cluck the Fish", 1))))));
        inOrder(draw(), "Cluck", "Owned", "Experim", "Nope", "Herring");
        chests.close();
        storage.close();
    }

    @Test
    void allShownIsOneLine() {
        open("(2/2) Fish Family", overview(2, 2), slot(10, "player_head", "Shrimp the Fish"),
                slot(11, "player_head", "Nope the Fish"));
        assertTrue(draw().contains("All 2 fish shown"), draw());
        assertTrue(parts().isEmpty());
        assertEquals(Optional.of(0L), value(CoralFish.MISSING));
        assertTrue(value(CoralFish.COST).isEmpty());
        assertTrue(value(CoralFish.CHEAPEST).isEmpty());
    }

    @Test
    void npcProfilesSeeNamesWithoutAMarket() {
        game.prices().valuation(Valuation.NPC);
        family();
        String text = draw();
        inOrder(text, "Cluck", "Experiment", "Herring", "Nope");
        for (String word : List.of("45k", "1.2M", "Total", "total", "price")) assertFalse(text.contains(word), text);
        assertTrue(parts().isEmpty());
        assertEquals(Optional.of(4L), value(CoralFish.MISSING));
        assertTrue(value(CoralFish.COST).isEmpty());
        assertTrue(value(CoralFish.CHEAPEST).isEmpty());
    }

    @Test
    void unknownBackwardsAndTwinNames() {
        game.prices().name("CHILL_THE_FISH", "Chill the Fish").name("CHILL_THE_FISH_2", "Chill the Fish")
                .lowestBin("CHILL_THE_FISH", 900).lowestBin("CHILL_THE_FISH_2", 700)
                .name("GORF_THE_FISH", "hsiF ehT gorF").lowestBin("GORF_THE_FISH", 800);
        open("(0/3) Fish Family", overview(0, 3), gone(10, "Brandnew the Fish"), gone(11, "hsiF ehT gorF"),
                gone(12, "Chill the Fish"));
        inOrder(draw(), "Chill", "700", "Frog", "800", "No price", "Brandnew", "At least", "1.5k");
        assertEquals(Optional.of(3L), value(CoralFish.MISSING));
    }

    @Test
    void aLongListIsCutAndCounted() {
        var slots = new ArrayList<SlotItem>(List.of(overview(0, 31)));
        for (int i = 0; i < 31; i++) {
            String name = "F" + (char) ('a' + i % 26) + i;
            slots.add(gone(9 + i, name + " the Fish"));
            game.prices().name(name.toUpperCase(Locale.ROOT) + "_THE_FISH", name + " the Fish");
            if (i < 12) game.prices().lowestBin(name.toUpperCase(Locale.ROOT) + "_THE_FISH", 1000 + i);
        }
        open("(0/31) Fish Family", slots.toArray(SlotItem[]::new));
        inOrder(draw(), "0/31", "Fa0", "Fh7", "+4 more", "19 without a price", "At least");
        game.kernel().settings().set(CoralFish.ROWS, 14L);
        inOrder(draw(), "Fl11", "No price", "+17 more");
        game.kernel().settings().set(CoralFish.ROWS, 31L);
        assertFalse(draw().contains("more"), draw());
    }

    @Test
    void pricesFollowTheItemListWhenItLoadsLate() {
        open("(0/1) Fish Family", overview(0, 1), gone(10, "Stew the Fish"));
        assertTrue(draw().contains("No price"), draw());
        game.prices().lowestBin("STEW_THE_FISH", 5000).name("STEW_THE_FISH", "Stew the Fish");
        game.ticks(21);
        inOrder(draw(), "Stew", "5k");
        assertFalse(draw().contains("No price"), draw());
    }

    @Test
    void closingOtherMenusIslandsAndAWarpLeaveNothing() {
        family();
        game.accept(new Facts.MenuClosed(1));
        nothing();
        open("Fish Family", overview(1, 5), gone(11, "Nope the Fish"));
        nothing();
        open("(1/5) Fish Family", slot(4, "cod", "Fish Family", "Fish Shown: 7/5"), gone(11, "Nope the Fish"));
        nothing();
        family();
        game.accept(new Facts.MenuClosed(1));
        warp("foraging_2");
        nothing();
        family();
        assertEquals(Optional.of(4L), value(CoralFish.MISSING));
        game.accept(new Facts.MenuClosed(1));
        warp("hub");
        family();
        nothing();
    }

    @Test
    void theirExamplesAreOurs() {
        var catalog = new PatternCatalog();
        MenuTypes.register(catalog);
        for (String title : List.of("(1/31) Fish Family", "(15/31) Fish Family")) {
            assertEquals("coral_fish", MenuTypes.recognise(catalog, title).orElseThrow().type());
        }
        assertTrue(MenuTypes.recognise(catalog, "(15/31) Fish Family Tree").isEmpty());
        for (var pattern : List.of(CoralFishPatterns.SHOWN, CoralFishPatterns.NAME)) {
            var entry = catalog.entries().stream().filter(e -> e.declared().equals(pattern)).findFirst().orElseThrow();
            assertEquals(Confidence.OBSERVED, entry.confidence());
            assertTrue(entry.source().startsWith("SkyHanni CoralFishHelper.kt"));
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches(), example);
        }
        assertFalse(CoralFishPatterns.NAME.compiled().matcher("the Fish").matches());
        assertFalse(CoralFishPatterns.NAME.compiled().matcher("Show Nope the Fish now").matches());
    }
}
