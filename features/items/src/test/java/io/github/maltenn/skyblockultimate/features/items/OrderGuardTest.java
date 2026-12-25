package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook.Level;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OrderGuardTest {
    private ReplayHarness game;
    private Instant now = Instant.parse("2026-12-25T12:00:00Z");

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        // Buying one now costs 36,000, selling one now gives 35,000.
        game.prices().name("ENCHANTED_DIAMOND", "Enchanted Diamond").bazaar("ENCHANTED_DIAMOND", 36_000, 35_000)
                .bazaarUpdated(now.minusSeconds(30));
    }

    /** The lore as BtrBz's parser test has it. */
    private static List<String> lore(boolean buy, String unit, String amount, String total) {
        return List.of("Bazaar", "", "Price per unit: " + unit + " coins", "",
                (buy ? "Order: " : "Selling: ") + amount + "x Enchanted Diamond",
                (buy ? "Total price: " : "You earn: ") + total + " coins");
    }

    private void open(boolean buy, List<String> lore) {
        game.accept(new Facts.MenuOpened(1, GameText.of(buy ? "Confirm Buy Order" : "Confirm Sell Offer"), 36));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(13, "minecraft:filled_map", null, 1,
                GameText.of(buy ? "Buy Order" : "Sell Offer"), lore.stream().map(GameText::of).toList()))));
    }

    private Optional<String> click(boolean buy, List<String> lore) {
        open(buy, lore);
        var icon = ItemReader.read(Map.of("id", ItemGuard.MENU_ICON_ID), buy ? "Buy Order" : "Sell Offer", lore, 1).orElseThrow();
        return game.services().itemGuard().check(icon, Action.MENU);
    }

    private List<String> hover() {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().tooltips().menuLines(menu, menu.items().getFirst()).stream()
                .map(line -> line.after() + " " + line.line().text()).toList();
    }

    @Test
    void ordinaryOrdersAreQuiet() {
        assertTrue(click(true, lore(true, "35,000.1", "640", "22,400,064")).isEmpty(), "one tick over the best order");
        assertTrue(hover().isEmpty());
        assertTrue(click(false, lore(false, "35,999.9", "640", "23,039,936")).isEmpty(), "one tick under the best offer");
        assertTrue(click(true, lore(true, "36,000", "640", "23,040,000")).isEmpty(), "the instant price itself");
        assertTrue(click(true, lore(true, "38,000", "640", "24,320,000")).isEmpty(), "six percent over");
        assertTrue(click(true, lore(true, "3,500", "640", "2,240,000")).isEmpty(), "too low never fills, and loses nothing");
        assertTrue(click(false, lore(false, "360,000", "640", "230,400,000")).isEmpty(), "too high never sells");
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void anExtraDigitAsksOnceAndSaysTheCoins() {
        var buy = lore(true, "360,000", "64", "23,040,000");
        assertEquals(Optional.of("costs 20.7M more than buying now"), click(true, buy));
        assertEquals(List.of("4 Costs 20.7M more than buying now"), hover());
        assertTrue(click(true, buy).isEmpty(), "the second click places it");
        var sell = lore(false, "3,500", "64", "224,000");
        assertEquals(Optional.of("gives 2M less than selling now"), click(false, sell));
        assertTrue(click(false, sell).isEmpty());
        game.kernel().settings().set(OrderGuard.MIN_LOSS, 5_000_000L);
        assertTrue(click(false, sell).isEmpty(), "under the player's own limit");
        assertTrue(hover().isEmpty());
    }

    @Test
    void theOrdersWaitingCountNotOnlyTheBestOne() {
        // 10 are offered at 36,000, the next 1,000 at 60,000: 500 at 50,000 each is cheaper than buying now.
        game.prices().bazaarBook("ENCHANTED_DIAMOND", new BazaarBook(List.of(new Level(35_000, 5_000, 3)),
                List.of(new Level(36_000, 10, 1), new Level(60_000, 1_000, 4)), 1_000, 1_000, now));
        assertTrue(click(true, lore(true, "50,000", "500", "25,000,000")).isEmpty());
        assertEquals(Optional.of("costs 5.2M more than buying now"), click(true, lore(true, "70,000", "500", "35,000,000")));
        // More than anyone offers: the rest counts at the order's own price.
        assertTrue(click(true, lore(true, "70,000", "5,000", "350,000,000")).isEmpty(), "too little is known to ask");
    }

    @Test
    void noTrustworthyPriceNoQuestion() {
        var buy = lore(true, "360,000", "64", "23,040,000");
        game.prices().bazaarUpdated(now.minusSeconds(600));
        assertTrue(click(true, buy).isEmpty(), "prices ten minutes old");
        assertTrue(hover().isEmpty());
        game.prices().bazaarUpdated(now);
        var unknown = List.of("Price per unit: 360,000 coins", "Order: 64x Mystery Thing", "Total price: 23,040,000 coins");
        assertTrue(click(true, unknown).isEmpty(), "a product without a price");
        assertTrue(click(true, List.of("Price per unit: lots", "Order: 64x Enchanted Diamond")).isEmpty(), "a line we cannot read");
        assertTrue(click(true, List.of("Order: 64x Enchanted Diamond")).isEmpty());
        // The same button outside the confirm page is none of ours.
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.MenuOpened(2, GameText.of("Your Bazaar Orders"), 36));
        var icon = ItemReader.read(Map.of("id", ItemGuard.MENU_ICON_ID), "Buy Order", buy, 1).orElseThrow();
        assertTrue(game.services().itemGuard().check(icon, Action.MENU).isEmpty());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    /** The page as recorded live on 2026-12-17, with made-up numbers: the button is the product's own item. */
    @Test
    void theRecordedPage() {
        game.prices().name("FLAWED_TOPAZ_GEM", "\uE01C Flawed Topaz Gemstone").bazaar("FLAWED_TOPAZ_GEM", 500, 400);
        for (String icon : List.of("\uE01C ", "")) {
            var lore = List.of("Bazaar", "", "Price per unit: 5,000.1 coins", "", "Order: 1,000x " + icon + "Flawed Topaz Gemstone",
                    "Total price: 5,000,100 coins", "", "Orders are shared by co-op!", "", "Click to submit order!");
            game.accept(new Facts.MenuOpened(1, GameText.of("Confirm Buy Order"), 36));
            game.accept(new Facts.MenuContents(1, List.of(new SlotItem(13, "minecraft:player_head", "FLAWED_TOPAZ_GEM", 1,
                    GameText.of("Buy Order"), lore.stream().map(GameText::of).toList()))));
            assertEquals(List.of("4 Costs 4.5M more than buying now"), hover());
        }
        // Another item's id, as a book has it, or none at all: by name.
        for (String id : List.of("FLAWED_TOPAZ_GEM", "ENCHANTED_BOOK", ItemGuard.MENU_ICON_ID)) {
            var button = ItemReader.read(Map.of("id", id), "Buy Order", List.of("Price per unit: 5,000.1 coins",
                    "Order: 1,00" + id.length() % 7 + "x \uE01C Flawed Topaz Gemstone"), 1).orElseThrow();
            var guard = game.services().itemGuard().check(button, Action.MENU);
            assertTrue(guard.orElse("").endsWith("more than buying now"), id + guard);
        }
    }

    @Test
    void booksAreFoundByTheirShownName() {
        game.prices().bazaar("ENCHANTMENT_ULTIMATE_BANK_3", 90, 80);
        var lore = List.of("Price per unit: 85,900 coins", "Order: 400x Bank III", "Total price: 34,360,000 coins");
        assertEquals(Optional.of("costs 34.3M more than buying now"), click(true, lore));
    }
}
