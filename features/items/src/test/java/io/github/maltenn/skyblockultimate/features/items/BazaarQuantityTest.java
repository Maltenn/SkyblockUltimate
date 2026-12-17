package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.BazaarMenusTest.button;
import static io.github.maltenn.skyblockultimate.features.items.BazaarMenusTest.menu;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions.Suggestion;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BazaarQuantityTest {
    private static final Menu PRODUCT = menu("Farming ➜ Wheat");
    private static final Menu BUY = menu("Wheat ➜ Instant Buy");
    private static final Menu ORDER = menu("How many do you want?", button("Custom Amount", "Buy up to 256x."));
    private static final List<String> LINES = List.of("", "", "", "");
    private final List<Map<String, Object>> events = new ArrayList<>();
    private ReplayHarness harness;
    private Settings settings;
    private Instant now = Instant.EPOCH;
    private Optional<Menu> current = Optional.empty();

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = harness.kernel().services().get(Settings.class);
        harness.prices().name("WHEAT", "Wheat").bazaar("WHEAT", 100, 90);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "garden", null));
        purse("500,000");
        harness.kernel().events().post(new InventorySnapshot(Map.of(8, item("MENU", 1), 2, item("WHEAT", 10))));
        harness.services().triggers().listen(Id.of("items.bazaar_quantity"), events::add);
    }

    private void purse(String amount) {
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: " + amount))));
    }

    private SkyblockItem item(String id, int count) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), id, List.of(), count).orElseThrow();
    }

    private Size open(Menu menu, SkyblockItem... items) {
        harness.kernel().events().post(new MenuChanged(Optional.of(menu), current));
        current = Optional.of(menu);
        var panels = harness.services().menuPanels();
        for (int i = 0; i < 20; i++) {
            panels.tick();
        }
        return panels.update(new MenuContents(current, List.of(items)), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
    }

    private void close() {
        harness.kernel().events().post(new MenuChanged(Optional.empty(), current));
        current = Optional.empty();
    }

    private List<Suggestion> sign() {
        return harness.services().signSuggestions().suggestAll(LINES);
    }

    @Test
    void inventoryAndPurseRefreshWithoutDuplicateTrigger() {
        open(PRODUCT);
        assertTrue(open(BUY).width() > 0);
        open(BUY);
        var values = harness.session().values();
        assertEquals(2230L, values.get(BazaarQuantity.SPACE).orElseThrow());
        assertEquals(2230L, values.get(BazaarQuantity.MAX).orElseThrow());
        assertEquals(4807L, values.get(BazaarQuantity.AFFORDABLE).orElseThrow());
        assertEquals(231920L, values.get(BazaarQuantity.COST).orElseThrow());
        assertEquals("space", values.get(BazaarQuantity.LIMIT).orElseThrow());
        assertEquals(104.0, values.get(BazaarQuantity.UNIT_PRICE).orElseThrow());
        assertEquals(List.of(Map.of("mode", "instant", "limit", "space", "max", 2230L, "cost", 231920L)), events);
        purse("1,040");
        assertEquals(10L, values.get(BazaarQuantity.MAX).orElseThrow());
        assertEquals("purse", values.get(BazaarQuantity.LIMIT).orElseThrow());
        assertEquals(1, events.size());
        close();
        assertTrue(values.get(BazaarQuantity.MAX).isEmpty());
        assertTrue(values.get(BazaarQuantity.SPACE).isEmpty());
        assertEquals("10", sign().getFirst().text());
        open(BUY);
        assertEquals(2, events.size());
    }

    @Test
    void orderCapAndSignLifetime() {
        open(PRODUCT);
        open(ORDER);
        var values = harness.session().values();
        assertEquals(90.1, values.get(BazaarQuantity.UNIT_PRICE).orElseThrow());
        assertEquals(256L, values.get(BazaarQuantity.MAX).orElseThrow());
        assertEquals("cap", values.get(BazaarQuantity.LIMIT).orElseThrow());
        assertTrue(values.get(BazaarQuantity.SPACE).isEmpty());
        // The new screen can initialize before the queue delivers the menu close.
        var atInit = sign();
        close();
        assertEquals(atInit, sign());
        assertEquals(List.of("256", "128", "64"), sign().stream().map(Suggestion::text).toList());
        now = now.plusSeconds(9);
        assertEquals(sign().getFirst(), harness.services().signSuggestions().suggest(LINES).orElseThrow());
        now = now.plusSeconds(1);
        assertTrue(sign().isEmpty());
    }

    @Test
    void choicesUseDepthAndCacheStackSize() {
        open(PRODUCT);
        open(menu(BUY.title(), button("Buy a stack", "Amount: 16x"),
                button("Fill my inventory!", "Amount: 500x", "Total: 100,000 coins")));
        assertEquals(208.0, harness.session().values().get(BazaarQuantity.UNIT_PRICE).orElseThrow());
        close();
        assertEquals(List.of("500", "250", "16"), sign().stream().map(Suggestion::text).toList());
        harness.kernel().events().post(new InventorySnapshot(Map.of()));
        assertTrue(sign().isEmpty());
        open(BUY);
        assertEquals(576L, harness.session().values().get(BazaarQuantity.SPACE).orElseThrow());
    }

    @Test
    void orderRequiresRecentUninterruptedProduct() {
        open(PRODUCT);
        close();
        now = now.plusSeconds(61);
        open(ORDER);
        close();
        assertTrue(sign().isEmpty());
        open(PRODUCT);
        open(menu("Chest"));
        open(ORDER);
        close();
        assertTrue(sign().isEmpty());
    }

    @Test
    void priceAndUnrelatedScreensClearOffers() {
        open(PRODUCT);
        open(ORDER);
        close();
        assertTrue(harness.services().signSuggestions().suggestAll(List.of("", "Enter price", "", "")).isEmpty());
        open(ORDER);
        open(menu("How much do you want to pay?"));
        close();
        assertTrue(sign().isEmpty());
        open(BUY);
        close();
        open(menu("Chest"));
        close();
        assertTrue(sign().isEmpty());
        open(BUY);
        close();
        harness.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "hub", null));
        assertTrue(sign().isEmpty());
    }

    @Test
    void independentSwitchesAndEmptyPurse() {
        settings.set(BazaarQuantity.SIGN, false);
        assertTrue(open(BUY).width() > 0);
        close();
        assertTrue(sign().isEmpty());
        settings.set(BazaarQuantity.SIGN, true);
        settings.set(BazaarQuantity.PANEL, false);
        assertEquals(Size.ZERO, open(BUY));
        close();
        assertEquals("2230", sign().getFirst().text());
        purse("0");
        open(BUY);
        close();
        assertTrue(sign().isEmpty());
    }

    @Test
    void unstackableFallbackAndTopPrice() {
        harness.prices().name("ENCHANTMENT_TEST_1", "Book").bazaar("ENCHANTMENT_TEST_1", 50, 40);
        settings.set(BazaarQuantity.ORDER_PRICE, "top");
        open(menu("Enchantments ➜ Book"));
        open(menu("How many do you want?"));
        assertEquals(40.0, harness.session().values().get(BazaarQuantity.UNIT_PRICE).orElseThrow());
        close();
        assertEquals(List.of("256", "128", "1"), sign().stream().map(Suggestion::text).toList());
    }

    @Test
    void fullInventoryAndBuyOneFallback() {
        open(menu(BUY.title(), button("Buy only one!", "Amount: 1x", "Price: 50"),
                button("Fill my inventory!", "Amount: 0x")));
        var values = harness.session().values();
        assertEquals(52.0, values.get(BazaarQuantity.UNIT_PRICE).orElseThrow());
        assertEquals(0L, values.get(BazaarQuantity.MAX).orElseThrow());
        assertEquals("space", values.get(BazaarQuantity.LIMIT).orElseThrow());
        close();
        assertTrue(sign().isEmpty());
    }

    @Test
    void auctionOwnsItsSign() {
        open(BUY);
        close();
        harness.prices().lowestBin("GEM", 1000).averageBin("GEM", 1000, 1500);
        open(new Menu("create_bin_auction", "Create BIN Auction", Optional.empty(), 54, List.of()), item("GEM", 64));
        close();
        assertEquals(List.of(new Suggestion("63900", "List for 63.9k")), sign());
    }
}
