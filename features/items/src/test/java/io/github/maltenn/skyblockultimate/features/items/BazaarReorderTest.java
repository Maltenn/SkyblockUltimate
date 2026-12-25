package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.BazaarMenusTest.*;
import static io.github.maltenn.skyblockultimate.features.items.BazaarReorder.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions.Suggestion;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class BazaarReorderTest {
    private static final Menu ORDERS = menu("Your Bazaar Orders",
            button("BUY Wheat", "Order amount: 64x", "Price per unit: 5.1 coins"));
    private static final Menu WHEAT = menu("Farming \u279c Wheat");
    private static final Menu COUNT = menu("How many do you want?", button("Custom Amount", "Buy up to 64x."));
    private static final Menu COST = menu("How much do you want to pay?");
    private static final List<String> BUY = List.of("", "", "Enter amount", "to order");
    private static final List<String> SELL = List.of("", "", "Enter amount", "to sell");
    private static final List<String> PRICE_LINES = List.of("", "", "Enter price", "Coins per unit");
    private final List<Map<String, Object>> events = new ArrayList<>();
    private ReplayHarness game;
    private long now = 1000;
    private Settings settings;
    private Values values;
    private Optional<Menu> current = Optional.empty();

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var features = module.features().stream().filter(f -> f.id().value().equals("items.bazaar_quantity")
                || f.id().value().equals("items.bazaar_reorder")).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), features));
        settings = game.kernel().settings();
        values = game.session().values();
        game.prices().name("WHEAT", "Wheat").bazaar("WHEAT", 6, 5.3);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        profile(1);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: 500,000"))));
        game.services().triggers().listen(Id.of("items.bazaar_cancelled"), events::add);
        game.services().triggers().listen(Id.of("items.bazaar_reordered"), events::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty());
        assertTrue(game.services().itemGuard().isEmpty());
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private boolean open(Menu menu) {
        game.kernel().events().post(new MenuChanged(Optional.ofNullable(menu), current));
        current = Optional.ofNullable(menu);
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        return panels.update(new MenuContents(current, List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer())).width() > 0;
    }

    private void cancel() {
        open(ORDERS);
        open(null);
        open(menu("Order options", button("Cancel Order", "64x missing items.")));
        open(null);
        chat("[Bazaar] Cancelled! Refunded 326.4 coins from cancelling Buy Order!");
    }

    private List<Suggestion> sign(List<String> lines) {
        var registry = game.services().signSuggestions();
        var answers = registry.suggestAll(lines);
        assertEquals(answers, registry.suggestAll(lines));
        return answers;
    }

    @Test
    void missingPriceAndExpiryWithoutMenuChanges() {
        settings.set(KEEP, 1L);
        chat("[Bazaar] Cancelled! Refunded 12x Wheat from cancelling sell offer!");
        assertEquals(0.0, events.getFirst().get("price"));
        assertTrue(values.get(PRICE).isEmpty());
        open(WHEAT);
        open(menu("At what price are you selling?"));
        assertTrue(sign(PRICE_LINES).isEmpty());
        now += 60000;
        game.ticks(20);
        assertTrue(values.get(ITEM).isEmpty());
    }

    @Test
    void sanitizesButtonAndRejectsEmptySearch() {
        chat("[Bazaar] Sell Offer Cancelled! Refunded 6x A;B&&C!");
        open(ORDERS);
        var buttons = game.services().menuButtons();
        assertEquals("bz ABC", buttons.buttons(current).getFirst().command());
        chat("[Bazaar] Sell Offer Cancelled! Refunded 6x ;&&!");
        assertTrue(buttons.buttons(current).isEmpty());
    }

    @Test
    void recoveryAndSetup() {
        cancel();
        assertEquals("Wheat", values.get(ITEM).orElseThrow());
        assertEquals("buy", values.get(SIDE).orElseThrow());
        assertEquals(64L, values.get(AMOUNT).orElseThrow());
        assertEquals(5.1, values.get(PRICE).orElseThrow());
        assertEquals(List.of(Map.of("item", "Wheat", "side", "buy", "amount", 64L, "price", 5.1)), events);
        assertTrue(open(ORDERS));
        var buttons = game.services().menuButtons();
        assertEquals("bz Wheat", buttons.buttons(current).getFirst().command());
        assertTrue(buttons.buttons(Optional.empty()).isEmpty());
        settings.set(BUTTON, false);
        assertTrue(buttons.buttons(current).isEmpty());
        settings.set(PANEL, false);
        assertFalse(open(ORDERS));
        settings.set(BUTTON, true);
        open(WHEAT);
        assertTrue(buttons.buttons(current).isEmpty());
        chat("[Bazaar] Buy Order Setup! 64x Wheat for 320 coins!");
        assertEquals(Map.of("side", "buy", "item", "Wheat"), events.getLast());
        assertTrue(values.get(ITEM).isEmpty());
        assertTrue(buttons.buttons(Optional.of(ORDERS)).isEmpty());
    }

    @Test
    void quantityFirstAndPriceAfterClose() {
        cancel();
        open(WHEAT);
        open(COUNT);
        var answers = sign(BUY);
        assertEquals(new Suggestion("64", "Canceled order"), answers.getFirst());
        assertTrue(answers.size() > 1);
        assertEquals(1, answers.stream().filter(s -> s.text().equals("64")).count());
        assertTrue(sign(SELL).stream().noneMatch(s -> s.label().equals("Canceled order")));
        open(null);
        assertEquals(answers, sign(List.of()));
        open(COST);
        assertTrue(values.get(SIGN).isEmpty());
        assertEquals(List.of(new Suggestion("5.1", "Old price · best now 5.3")), sign(PRICE_LINES));
        open(null);
        assertEquals(sign(PRICE_LINES), sign(List.of()));
        settings.set(SIGN_PRICE, false);
        assertTrue(sign(PRICE_LINES).isEmpty());
        settings.set(SIGN_PRICE, true);
        now += 10001;
        assertTrue(sign(PRICE_LINES).isEmpty());
    }

    @Test
    void standaloneOnlyForMatchingSignAndProduct() {
        settings.set(Setting.toggle("items.bazaar_quantity.enabled", true), false);
        game.kernel().features().refresh();
        cancel();
        open(menu("Mining \u279c Coal"));
        open(COUNT);
        assertTrue(sign(BUY).isEmpty());
        open(WHEAT);
        open(COUNT);
        assertEquals(List.of(new Suggestion("64", "Canceled order")), sign(BUY));
        assertTrue(sign(SELL).isEmpty());
        assertTrue(sign(List.of("", "", "Enter amount", "of crafts")).isEmpty());
        assertTrue(sign(List.of("unknown")).isEmpty());
        settings.set(SIGN_AMOUNT, false);
        assertTrue(sign(BUY).isEmpty());
        settings.set(SIGN_AMOUNT, true);
        now += 60001;
        assertTrue(sign(BUY).isEmpty());
        settings.set(KEEP, 1L);
        assertTrue(values.get(ITEM).isEmpty());
    }

    @Test
    void sellAndProfileAndDisable() {
        open(menu("Co-op Bazaar Orders", button("SELL Wheat", "Offer amount: 12x", "Price per unit: 5 coins")));
        chat("[Bazaar] Cancelled! Refunded 12x Wheat from cancelling sell offer!");
        open(WHEAT);
        assertEquals("12", sign(SELL).getFirst().text());
        assertTrue(sign(BUY).isEmpty());
        open(menu("At what price are you selling?"));
        assertEquals(new Suggestion("5", "Old price"), sign(PRICE_LINES).getFirst());
        profile(2);
        assertTrue(values.get(ITEM).isEmpty());
        cancel();
        open(ORDERS);
        assertFalse(game.services().menuButtons().buttons(current).isEmpty());
        settings.set(Setting.toggle("items.bazaar_reorder.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(ITEM).isEmpty());
        assertTrue(values.get(AMOUNT).isEmpty());
        assertTrue(values.get(PRICE).isEmpty());
        assertTrue(values.get(SIDE).isEmpty());
        assertTrue(game.services().menuButtons().buttons(current).isEmpty());
    }

    @Test
    void marketPricesShowOneDecimal() {
        assertEquals("6134.4", ReorderCard.market(6134.400000000001));
        assertEquals("770", ReorderCard.market(770.04));
    }
}
