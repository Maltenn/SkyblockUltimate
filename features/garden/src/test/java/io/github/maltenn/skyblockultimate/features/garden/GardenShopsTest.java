package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static io.github.maltenn.skyblockultimate.features.garden.GardenShops.*;
import static io.github.maltenn.skyblockultimate.features.garden.ShopRead.Unit.*;
import static io.github.maltenn.skyblockultimate.features.garden.ShopReadTest.item;
import static org.junit.jupiter.api.Assertions.*;

class GardenShopsTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> reads = new ArrayList<>(), changes = new ArrayList<>();
    private final SkyblockItem a = item("A", "Cost", "10 Brass");
    private final SkyblockItem b = item("B", "Cost", "20 Copper");

    @BeforeEach void start() {
        game = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        settings = game.kernel().settings();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
        game.prices().npc("A", 100).npc("B", 120).npc("C", 150);
        game.services().triggers().listen(Id.of("garden.shop_read"), reads::add);
        game.services().triggers().listen(Id.of("garden.shop_best_changed"), changes::add);
    }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789ab" + id), false));
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private MenuContents menu(String title, SkyblockItem... items) {
        var slots = new ArrayList<MenuItem>();
        for (var i : items) slots.add(new MenuItem(10 + slots.size(), "paper", Optional.of(i.id()), i.count(), i.name(), i.lore()));
        return new MenuContents(Optional.of(new Menu(Menu.UNKNOWN, title, Optional.empty(), 54, slots)), List.of(items));
    }

    private String panel(MenuContents contents) {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(contents, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(300, 150);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private void board(String... lines) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Arrays.stream(lines).map(GameText::of).toList()));
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    @Test void live() {
        profile(1);
        board("Brass: 260");
        var sky = menu("SkyMart Pests", a, b);
        String text = panel(sky);
        assertTrue(text.contains("Garden shops") && text.contains("×26") && !text.contains("Open Phillip"), text);
        assertEquals(10d, values.get(rate(BRASS)).orElseThrow());
        assertEquals("A", values.get(best(BRASS)).orElseThrow());
        assertEquals("skymart", values.get(OPEN).orElseThrow());
        assertEquals(2L, values.get(AFFORDABLE).orElseThrow());
        assertEquals(2600d, values.get(ValueKey.of("garden.shop_brass_value", Double.class)).orElseThrow());
        var menu = sky.menu().orElseThrow();
        assertTrue(game.services().slotOverlays().menuSlotDecoration(menu.items().getFirst(), menu).isEmpty());
        assertTrue(game.services().tooltips().lines(a, false).isEmpty());
        settings.set(ROWS, 1L);
        assertFalse(panel(sky).contains("×13"));
        settings.set(PANEL, false);
        assertFalse(panel(sky).contains("Garden shops"));
        assertEquals("A", values.get(best(BRASS)).orElseThrow());
        assertEquals(1, reads.size());
        game.kernel().events().post(new MenuChanged(Optional.empty(), sky.menu()));
        assertTrue(values.get(OPEN).isEmpty() && values.get(AFFORDABLE).isEmpty());
        assertEquals(10d, values.get(rate(BRASS)).orElseThrow());
        for (int price : List.of(240, 250)) {
            game.prices().npc("B", price);
            game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        }
        assertEquals(1, changes.size());
        assertEquals("B", changes.getFirst().get("item"));
        settings.set(Setting.toggle("garden.shops.enabled", true), false);
        game.kernel().features().refresh();
        for (var key : List.of(WALLET, OPEN, AFFORDABLE, rate(BRASS), best(BRASS))) assertTrue(values.get(key).isEmpty());
    }

    @Test void tiersAndPests() {
        profile(1);
        board("GOLD medals: 2", "SILVER medals: 5", "BRONZE medals: 1");
        var anita = menu("Anita", item("A", "Cost", "Gold medal"), item("B", "Cost", "Silver medal x2"),
                item("C", "Cost", "Bronze medal"));
        String text = panel(anita);
        assertTrue(text.contains("2 Gold") && text.contains("5 Silver") && text.contains("1 Bronze"), text);
        assertEquals(100d, values.get(rate(GOLD)).orElseThrow());
        assertEquals(60d, values.get(rate(SILVER)).orElseThrow());
        assertEquals(150d, values.get(rate(BRONZE)).orElseThrow());
        assertEquals("silver", reads.getFirst().get("currency"));
        assertEquals(650d, values.get(WALLET).orElseThrow());
        game.kernel().events().post(new InventorySnapshot(Map.of(9, VacuumReadTest.bag("b", 20))));
        assertEquals(20L, values.get(VacuumTracker.PESTS).orElseThrow());
        var phillip = menu("Pesthunter's Wares", item("A", "Cost", "10 Pests"));
        String card = panel(phillip);
        assertTrue(card.contains("Gold") && !card.contains("Open SkyMart"), card);
        assertEquals(850d, values.get(WALLET).orElseThrow());
        panel(menu("Pesthunter's Wares", item("A", "Cost", "10 Pests"), item("B", "Vacuum Bag: 5  Pests")));
        assertEquals(700d, values.get(WALLET).orElseThrow());
    }

    @Test void grandBakery() {
        profile(1);
        var icon = item("X", "Your Kernels: 1,204");
        var shop = menu("Grand Bakery", icon, item("A", "Cost", "25 Kernels"),
                item("C", "Cost", "50 Kernels", "Freshly Baked Talisman"), item("D", "Cost", "1,000 Kernels"));
        assertFalse(panel(shop).contains("Kernel"), "the baker stands in the Hub");
        location("hub");
        game.kernel().events().post(new MenuChanged(shop.menu(), Optional.empty()));
        String text = panel(shop);
        for (String token : List.of("Grand Bakery", "1,204 Kernels", "4 per Kernel · ×48", "1 not sellable",
                "No price for Freshly Baked Talisman")) assertTrue(text.contains(token), text);
        assertFalse(text.contains("Open SkyMart"), "the Garden's shops are no comparison here");
        assertTrue(text.contains("Wallet") && !text.contains("without"), text);
        assertEquals(4d, values.get(rate(ShopRead.Unit.KERNELS)).orElseThrow());
        assertEquals("bakery", values.get(OPEN).orElseThrow());
        game.accept(new Facts.Chat(GameText.of(ShopPatterns.KERNEL_GAIN.examples().getFirst()), false));
        assertEquals(1205L, values.get(GardenShops.KERNELS).orElseThrow());
        game.warp("mini2", "garden", "Apple", "12345678-1234-1234-1234-123456789ab1");
        assertEquals(1205L, values.get(GardenShops.KERNELS).orElseThrow());
        assertEquals(4d, values.get(rate(ShopRead.Unit.KERNELS)).orElseThrow());
        board("Brass: 260");
        String sky = panel(menu("SkyMart Pests", a));
        assertTrue(sky.contains("Garden shops") && !sky.contains("Kernel"), sky);
        double brass = values.get(ValueKey.of("garden.shop_brass_value", Double.class)).orElseThrow();
        assertTrue(sky.lines().anyMatch(l -> l.contains("Wallet") && l.contains(GardenHud.compact(Math.round(brass)) + " without")),
                "4,820 coins in Kernels are not in this wallet: " + sky);
        profile(2);
        assertTrue(values.get(GardenShops.KERNELS).isEmpty());
    }

    @Test void staleAndUnpriced() {
        profile(1);
        board("Brass: 3");
        var sky = menu("SkyMart Tools", a, item("C", "Cost", "1 Brass", "Jacob's Ticket x32"),
                item("D", "Cost", "2 Brass"), item("B", "Cost", "10 Brass", "???"));
        String text = panel(sky);
        for (String token : List.of("7 more needed", "1 not readable", "1 not sellable", "No price for Jacob's Ticket")) {
            assertTrue(text.contains(token), text);
        }
        var book = new ShopBook();
        book.put(ShopRead.Kind.SKYMART, "Tools", List.of(new ShopBook.Entry("A", "A", 1, BRASS, 10,
                0, List.of(), true)), 0);
        var rates = ShopRates.price(book, game.prices(), "auto", 0, .01);
        var cards = new ShopCards(rates, new ShopWallet(), 9 * 86400, 7);
        assertTrue(cards.panel(ShopRead.Kind.ANITA, 1, true).toString().contains("seen 9d ago"));
    }

    @Test void profilesAndVisitor() {
        location("hub");
        assertFalse(panel(menu("SkyMart Pests", a)).contains("Garden shops"));
        assertTrue(values.get(rate(BRASS)).isEmpty());
        board("GOLD medals: 174");
        var gold = ValueKey.of("garden.medals_gold", Long.class);
        var anita = menu("Anita", item("A", "Cost", "Gold medal"));
        assertTrue(panel(anita).contains("Garden shops"));
        profile(1);
        assertFalse(panel(menu("Anita", item("A", "Cost", "Wheat x5"))).contains("Garden shops"));
        assertEquals(100d, values.get(rate(GOLD)).orElseThrow());
        assertEquals(174L, values.get(gold).orElseThrow());
        profile(2);
        assertTrue(values.get(rate(GOLD)).isEmpty() && values.get(gold).isEmpty());
        var upper = menu("Jacob", item("A", "Contests")).menu();
        game.kernel().events().post(new MenuChanged(upper, Optional.empty()));
        game.kernel().events().post(new MenuChanged(menu("Jacob", item("A", "Contests"),
                item("A", "GOLD medals: 12")).menu(), upper));
        panel(menu("Anita", item("B", "Cost", "Gold medal")));
        assertEquals(12L, values.get(gold).orElseThrow());
        profile(1);
        assertEquals("A", values.get(best(GOLD)).orElseThrow());
        assertEquals(174L, values.get(gold).orElseThrow());
        profile(2);
        assertEquals("B", values.get(best(GOLD)).orElseThrow());
        assertEquals(12L, values.get(gold).orElseThrow());
    }

    @Test void breakdownAndNpcChoice() {
        profile(1);
        game.prices().npc("JACOBS_TICKET", 1).name("JACOBS_TICKET", "Jacob's Ticket").bazaar("A", 1000, 900);
        panel(menu("Anita", item("A", "Cost", "Gold medal", "Jacob's Ticket x32")));
        settings.set(PRICE, "npc");
        assertEquals(68d, values.get(rate(GOLD)).orElseThrow(), "100 at the NPC less 32 tickets");
        var book = new ShopBook();
        book.put(ShopRead.Kind.ANITA, "", List.of(new ShopBook.Entry("A", "A", 1, GOLD, 1, 0,
                List.of(new ShopRead.Material("Jacob's Ticket", Optional.of("JACOBS_TICKET"), 32)), true)), 0);
        var tip = ShopCards.breakdown(ShopRates.price(book, game.prices(), "npc", 0, .01).rows().getFirst());
        assertEquals(List.of("Sells for 100", "Jacob's Ticket ×32: −32", "Leaves 68 for 1 Gold", "9 per Bronze"), tip.lore());
    }
}
