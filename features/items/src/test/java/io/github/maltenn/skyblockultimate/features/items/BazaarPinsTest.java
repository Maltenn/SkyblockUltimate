package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricePoint;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BazaarPinsTest {
    private ReplayHarness game;
    private final Instant now = Instant.parse("2026-12-25T12:00:00Z");
    private int window;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        var day = new ArrayList<PricePoint>();
        for (int i = 0; i < 8; i++) day.add(new PricePoint(now.minusSeconds(80_000 - i * 10_000L), 10_000_000, 9_900_000));
        game.prices().name("BOOSTER_COOKIE", "Booster Cookie").bazaar("BOOSTER_COOKIE", 9_400_000, 9_300_000)
                .bazaarHistory("BOOSTER_COOKIE", Duration.ofDays(1), day)
                .name("ENCHANTED_DIAMOND", "Enchanted Diamond").bazaar("ENCHANTED_DIAMOND", 36_000, 35_000);
    }

    private void open(String title, String... names) {
        game.accept(new Facts.MenuOpened(++window, GameText.of(title), 36));
        var slots = new ArrayList<SlotItem>();
        for (String name : names) slots.add(new SlotItem(10 + slots.size(), "minecraft:paper", null, 1, GameText.of(name), List.of()));
        game.accept(new Facts.MenuContents(window, slots));
    }

    private String panel() {
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var panels = game.services().menuPanels();
        var canvas = new TextCanvas(400, 240);
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private List<PanelPart> parts() {
        return IntStream.range(0, 200).mapToObj(y -> game.services().menuPanels().partAt(20, y))
                .flatMap(java.util.Optional::stream).distinct().toList();
    }

    @Test
    void pinOnTheProductPageAndOpenFromAnyBazaarPage() {
        open("Bazaar ➜ Farming", "Wheat");
        assertFalse(panel().contains("Pinned"), "nothing pinned, nothing shown");
        open("Oddities ➜ Booster Cookie", "Buy Instantly", "Sell Instantly");
        assertTrue(panel().contains("Pin this product"), panel());
        parts().stream().flatMap(part -> part.local().stream()).findFirst().orElseThrow().run();
        assertEquals("BOOSTER_COOKIE", game.kernel().settings().get(BazaarPins.LIST));
        String product = panel();
        assertTrue(product.contains("Booster Cookie") && product.contains("9.4M -6%") && product.contains("Unpin this product"), product);
        assertTrue(parts().stream().noneMatch(part -> part.click().isPresent()), "the open product needs no click");

        game.kernel().settings().set(PriceAlerts.LIST, "BOOSTER_COOKIE<9000000");
        open("Bazaar ➜ Farming", "Wheat");
        assertTrue(panel().contains("Booster Cookie"), panel());
        var row = parts().stream().filter(part -> part.click().isPresent()).findFirst().orElseThrow();
        assertEquals("bz Booster Cookie", row.click().orElseThrow().command());
        assertEquals(List.of("Buy now: 9.4M", "Sell now: 9.3M", "Since yesterday: -6%", "Alert below 9M", "Click to open"),
                row.tip().orElseThrow().lore());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private static SlotItem icon(int slot, String id, String name, String... lore) {
        return new SlotItem(slot, "minecraft:paper", id, 1, GameText.of(name),
                java.util.stream.Stream.of(lore).map(GameText::of).toList());
    }

    /** Titles, slots and lines of the live recording of 2026-12-14: a group of products is titled like one of them. */
    @Test
    void aGroupTitledLikeAProductIsNoProductPage() {
        game.prices().name("COAL", "Coal").bazaar("COAL", 8, 6);
        game.accept(new Facts.MenuOpened(++window, GameText.of("Mining ➜ Coal"), 36));
        game.accept(new Facts.MenuContents(window, List.of(icon(10, "COAL", "Coal", "Common commodity", "", "Loading..."),
                icon(12, "ENCHANTED_COAL", "Enchanted Coal", "Uncommon commodity", "", "Loading..."))));
        assertFalse(panel().contains("Pin this product"), panel());
        assertTrue(alert("below 5").contains("Say which item"), alert("below 5"));
        // The product itself, and one whose title the game cuts short.
        game.accept(new Facts.MenuOpened(++window, GameText.of("Coal ➜ Coal"), 36));
        game.accept(new Facts.MenuContents(window, List.of(icon(10, null, "Buy Instantly", "Coal", "", "Price per unit: 8 coins"),
                icon(13, "COAL", "Coal", "Collection Item"))));
        assertTrue(panel().contains("Pin this product"), panel());
        assertTrue(alert("below 5").startsWith("Alert: Coal below 5"));
        game.accept(new Facts.MenuOpened(++window, GameText.of("Enchanted Things ➜ Enchanted Dia"), 36));
        game.accept(new Facts.MenuContents(window, List.of(icon(10, null, "Buy Instantly", "Enchanted Diamond", "", "Loading..."))));
        assertTrue(panel().contains("Pin this product"), panel());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private String alert(String words) {
        return game.services().modCommands().run("alert " + words).text();
    }

    @Test
    void aGemstoneOpensWithoutItsIcon() {
        game.prices().name("FLAWED_TOPAZ_GEM", "\uE01C Flawed Topaz Gemstone").bazaar("FLAWED_TOPAZ_GEM", 470, 380);
        game.kernel().settings().set(BazaarPins.LIST, "FLAWED_TOPAZ_GEM");
        open("Bazaar ➜ Mining", "Gemstones");
        assertTrue(panel().contains("Flawed Topaz"), panel());
        var row = parts().stream().filter(part -> part.click().isPresent()).findFirst().orElseThrow();
        assertEquals("bz Flawed Topaz Gemstone", row.click().orElseThrow().command());
    }

    @Test
    void aShortHistoryIsNotCalledYesterday() {
        var hour = new ArrayList<PricePoint>();
        for (int i = 0; i < 8; i++) hour.add(new PricePoint(now.minusSeconds(2_400 - i * 300L), 40_000, 39_000));
        game.prices().bazaarHistory("ENCHANTED_DIAMOND", Duration.ofDays(1), hour);
        game.kernel().settings().set(BazaarPins.LIST, "ENCHANTED_DIAMOND");
        open("Bazaar ➜ Farming", "Wheat");
        panel();
        var lore = parts().stream().filter(part -> part.click().isPresent()).findFirst().orElseThrow().tip().orElseThrow().lore();
        assertTrue(lore.contains("In the last 40m: -10%"), lore.toString());
    }

    @Test
    void theListKeepsItsOrderAndItsLimit() {
        var book = new BazaarPinBook(game.kernel().settings(), game.prices());
        assertTrue(book.toggle("BOOSTER_COOKIE") && book.toggle("ENCHANTED_DIAMOND"));
        assertEquals(List.of("Booster Cookie", "Enchanted Diamond"), book.entries().stream().map(e -> e.name()).toList());
        book.move("ENCHANTED_DIAMOND", -1);
        book.move("ENCHANTED_DIAMOND", -1);
        assertEquals("ENCHANTED_DIAMOND,BOOSTER_COOKIE", game.kernel().settings().get(BazaarPins.LIST));
        book.remove("BOOSTER_COOKIE");
        assertTrue(book.toggle("ENCHANTED_DIAMOND"));
        assertEquals("", game.kernel().settings().get(BazaarPins.LIST));
        for (int i = 0; i < BazaarPinBook.LIMIT; i++) assertTrue(book.toggle("ITEM_" + i));
        assertFalse(book.toggle("ONE_MORE"));
        assertEquals(BazaarPinBook.LIMIT, BazaarPinBook.parse("a,B,,ITEM_1,ITEM_1," + game.kernel().settings().get(BazaarPins.LIST)).size());
        assertEquals("±0%", BazaarPinBook.percent(0.3));
        assertEquals("+12%", BazaarPinBook.percent(12.2));
        assertTrue(BazaarPinBook.change(List.of(), 5).isEmpty());
    }
}
