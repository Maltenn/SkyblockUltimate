package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.*;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BookRouteTest {
    private static BookRoutes.Book book(String enchant, int level) { return new BookRoutes.Book(enchant, level); }

    private static String id(String enchant, int level) { return book(enchant, level).key(); }

    @Test
    void cheapestStartingLevelWins() {
        var one = new FixedPrices().bazaar(id("ULTIMATE_THE_ONE", 4), 124_900_000, 112_000_000)
                .bazaar(id("ULTIMATE_THE_ONE", 5), 300_000_000, 116_300_000);
        assertEquals(new BookRoutes.Route(4, 2, 249_800_000, OptionalDouble.of(50_200_000)),
                BookRoutes.buy(book("ULTIMATE_THE_ONE", 5), one, 5, 0).orElseThrow());
        var wise = new FixedPrices().bazaar(id("ULTIMATE_WISE", 1), 39_100, 20_500)
                .bazaar(id("ULTIMATE_WISE", 2), 55_900, 31_500).bazaar(id("ULTIMATE_WISE", 5), 775_400, 514_900);
        assertEquals(2, BookRoutes.buy(book("ULTIMATE_WISE", 5), wise, 5, 0).orElseThrow().from());
        assertTrue(BookRoutes.buy(book("ULTIMATE_WISE", 5), wise, 50, 0).isEmpty());
        assertTrue(BookRoutes.buy(book("ULTIMATE_WISE", 5), wise, 5, 1_000_000).isEmpty());
        assertTrue(BookRoutes.buy(book("ULTIMATE_WISE", 1), wise, 5, 0).isEmpty());
    }

    @Test
    void booksThatDoNotCombineHaveNoRoute() {
        // Their top levels are bought or found, never combined.
        for (String enchant : List.of("EXPERIENCE", "LIFE_STEAL", "SYPHON", "DEDICATION", "CHAMPION", "FIRST_STRIKE",
                "ULTIMATE_ONE_FOR_ALL", "ULTIMATE_NEW")) {
            var prices = new FixedPrices().bazaar(id(enchant, 3), 9_000, 8_000).bazaar(id(enchant, 4), 548_200, 359_900)
                    .bazaar(id(enchant, 5), 16_800_000, 15_000_000);
            assertTrue(BookRoutes.buy(book(enchant, 5), prices, 0, 0).isEmpty(), enchant);
            assertTrue(BookRoutes.sell(book(enchant, 4), 2, prices, 0, 0, 0).isEmpty(), enchant);
        }
        var dedication = new FixedPrices().bazaar(id("DEDICATION", 1), 100_000, 90_000)
                .bazaar(id("DEDICATION", 3), 1_700_000, 959_000).bazaar(id("DEDICATION", 4), 18_400_000, 16_000_000);
        assertEquals(4, BookRoutes.buy(book("DEDICATION", 3), dedication, 5, 0).orElseThrow().copies());
        assertEquals(3, BookRoutes.sell(book("DEDICATION", 1), 16, dedication, 0, 0, 0).orElseThrow().to());
        assertTrue(BookRoutes.buy(book("ULTIMATE_FLOWSTATE", 4), new FixedPrices()
                .bazaar(id("ULTIMATE_FLOWSTATE", 3), 1, 1), 0, 0).isEmpty());
        var six = new FixedPrices().bazaar(id("FEAST", 5), 1, 1).bazaar(id("FEAST", 6), 900, 900);
        assertTrue(BookRoutes.buy(book("FEAST", 6), six, 0, 0).isEmpty());
        assertTrue(BookRoutes.sell(book("FEAST", 5), 2, six, 0, 0, 0).isEmpty());
    }

    @Test
    void copiesClimbTheOfferLadder() {
        var one = new BazaarBook.Level(100, 1, 1);
        var prices = new FixedPrices().bazaar(id("ULTIMATE_REND", 4), 100, 1).bazaar(id("ULTIMATE_REND", 5), 1000, 1)
                .bazaarBook(id("ULTIMATE_REND", 4), new BazaarBook(List.of(), List.of(one), 0, 0, Instant.EPOCH));
        assertTrue(BookRoutes.buy(book("ULTIMATE_REND", 5), prices, 0, 0).isEmpty(), "only one is offered");
        prices.bazaarBook(id("ULTIMATE_REND", 4), new BazaarBook(List.of(),
                List.of(one, new BazaarBook.Level(700, 5, 2)), 0, 0, Instant.EPOCH));
        assertEquals(800, BookRoutes.buy(book("ULTIMATE_REND", 5), prices, 0, 0).orElseThrow().cost());
        // Fatal Tempo V had no offer at all in the recording.
        var none = new FixedPrices().bazaar(id("ULTIMATE_FATAL_TEMPO", 1), 99_700_000, 90_400_000);
        assertTrue(BookRoutes.buy(book("ULTIMATE_FATAL_TEMPO", 5), none, 5, 50_000).orElseThrow().saving().isEmpty());
        var cheap = new FixedPrices().bazaar(id("TURBO_WARTS", 1), 299, 1);
        assertTrue(BookRoutes.buy(book("TURBO_WARTS", 4), cheap, 5, 50_000).isEmpty(), "small change stays quiet");
    }

    @Test
    void sellingCombinesOnlyWhatIsHeld() {
        var prices = new FixedPrices().bazaar(id("ULTIMATE_LEGION", 4), 20_000_000, 1_700_000)
                .bazaar(id("ULTIMATE_LEGION", 5), 36_700_000, 33_600_000);
        assertTrue(BookRoutes.sell(book("ULTIMATE_LEGION", 4), 1, prices, 0.01, 5, 0).isEmpty());
        var merge = BookRoutes.sell(book("ULTIMATE_LEGION", 4), 2, prices, 0.01, 5, 0).orElseThrow();
        assertEquals(5, merge.to());
        assertEquals(30_200_000 * 0.99, merge.gain(), 1);
    }

    @Test
    void menuNamesBecomeProducts() {
        var prices = new FixedPrices().bazaar(id("ULTIMATE_BOBBIN_TIME", 3), 1, 1).bazaar(id("ULTIMATE_REITERATE", 1), 1, 1)
                .bazaar(id("ULTIMATE_WISE", 5), 1, 1).bazaar(id("SMITE", 6), 1, 1);
        assertEquals(book("ULTIMATE_BOBBIN_TIME", 4), BazaarNames.book("Bobbin' Time IV", prices).orElseThrow());
        assertEquals(book("ULTIMATE_REITERATE", 5), BazaarNames.book("Duplex V", prices).orElseThrow());
        assertEquals(book("ULTIMATE_WISE", 5), BazaarNames.book("Ultimate Wise V", prices).orElseThrow());
        assertEquals(book("SMITE", 6), BazaarNames.book("Smite VI", prices).orElseThrow());
        prices.bazaar(id("PRISTINE", 1), 1, 1).bazaar(id("SYPHON", 4), 1, 1).bazaar(id("STRONG_MANA", 9), 1, 1);
        assertEquals(book("PRISTINE", 5), BazaarNames.book("Prismatic V", prices).orElseThrow());
        assertEquals(book("SYPHON", 5), BazaarNames.book("Drain V", prices).orElseThrow());
        assertEquals(book("STRONG_MANA", 10), BazaarNames.book("Strong Vitality X", prices).orElseThrow());
        assertTrue(BazaarNames.book("Smite", prices).isEmpty());
        assertTrue(BazaarNames.book("Unknown V", prices).isEmpty());
    }

    @Test
    void listProductPageAndHeldBooks(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        // The pin line of a product page is another feature's.
        game.kernel().settings().set(Setting.toggle("items.bazaar_pins.enabled", true), false);
        game.prices().bazaar(id("ULTIMATE_THE_ONE", 4), 124_900_000, 40_000_000)
                .bazaar(id("ULTIMATE_THE_ONE", 5), 300_000_000, 116_300_000);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        var icon = new MenuItem(38, "minecraft:enchanted_book", Optional.empty(), 1, "The One 4-5", List.of("2 products", "",
                "▶ The One IV 112M | 124.9M", "▶ The One V 116.3M | 300M", "", "Click to view products!"));
        var list = new Menu("bazaar_item", "Enchantments ➜ Ultimate Enchant", Optional.of("Ultimate Enchant"), 54, List.of(icon));
        var lines = game.services().tooltips().menuLines(list, icon);
        assertEquals(List.of("V: Combine 2× IV for 249.8M, saves 50.2M"),
                lines.stream().map(line -> line.line().text()).toList());
        assertEquals(3, lines.getFirst().after());
        assertEquals(Size.ZERO, panel(game, list));

        var button = new MenuItem(10, "minecraft:golden_horse_armor", Optional.empty(), 1, "Buy Instantly",
                List.of("The One V", "", "Price per unit: 300,000,000 coins"));
        var page = new Menu("bazaar_item", "The One ➜ The One V", Optional.of("The One V"), 36, List.of(button));
        assertTrue(panel(game, page).height() > 0);

        var held = ItemReader.read(ItemReader.parseJson("{\"id\":\"ENCHANTED_BOOK\",\"enchantments\":{\"ultimate_the_one\":4}}"),
                "Enchanted Book", List.of(), 1).orElseThrow();
        assertEquals(id("ULTIMATE_THE_ONE", 4), game.prices().priceKey(held));
        assertEquals(List.of(), combine(game, held));
        game.kernel().events().post(new InventorySnapshot(Map.of(3, held, 4, held)));
        // (116.3M - 2 x 40M) after 1.25 % tax.
        assertEquals(List.of("Combine 2 to V before selling: +35.8M"), combine(game, held));
        game.prices().valuation(Valuation.NPC);
        assertEquals(Size.ZERO, panel(game, page));
        assertEquals(List.of(), combine(game, held));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void theExperimentRngMeterPricesDropsByName(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.prices().bazaar("ENCHANTMENT_THUNDERLORD_7", 5_000_000, 4_000_000).bazaar("TITANIC_EXP_BOTTLE", 900_000, 800_000)
                .lowestBin("GUARDIAN;4", 30_000_000);
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "dynamic", null));
        assertEquals(List.of("Bazaar: Buy 5M / Sell 4M"), rng(game, "(1/2) Experimentation Table RNG", "Thunderlord VII", 'f'));
        assertEquals(List.of("Bazaar: Buy 900k / Sell 800k"),
                rng(game, "Experimentation Table RNG", "Titanic Experience Bottle", '9'));
        assertEquals(List.of("Lowest BIN: 30M"), rng(game, "Experimentation Table RNG", "Guardian", '6'));
        assertEquals(List.of(), rng(game, "Experimentation Table RNG", "Guardian", '7'), "no rarity, no price");
        assertEquals(List.of(), rng(game, "Experimentation Table RNG", "Go Back", 'a'));
        assertEquals(List.of(), rng(game, "Experimentation Table", "Thunderlord VII", 'f'));
        game.kernel().settings().set(PriceTooltips.BAZAAR, false);
        assertEquals(List.of(), rng(game, "Experimentation Table RNG", "Thunderlord VII", 'f'));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private static List<String> rng(ReplayHarness game, String title, String name, char colour) {
        var icon = new MenuItem(10, "minecraft:enchanted_book", Optional.empty(), 1, name,
                List.of("Odds: 0.1%", "", "Click to select!"), false, colour);
        var lines = game.services().tooltips().menuLines(new Menu(Menu.UNKNOWN, title, Optional.empty(), 54, List.of(icon)), icon);
        assertTrue(lines.stream().allMatch(line -> line.after() == 2));
        return lines.stream().map(line -> line.line().text()).toList();
    }

    private static List<String> combine(ReplayHarness game, SkyblockItem item) {
        return game.services().tooltips().lines(item).stream().map(TooltipLine::text)
                .filter(text -> text.startsWith("Combine")).toList();
    }

    private static Size panel(ReplayHarness game, Menu menu) {
        game.kernel().services().get(MenuPanels.class).refresh();
        return game.services().menuPanels().update(new MenuContents(Optional.of(menu), List.of()),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
    }
}
