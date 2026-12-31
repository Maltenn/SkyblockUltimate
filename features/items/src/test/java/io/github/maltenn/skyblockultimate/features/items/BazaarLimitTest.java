package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.BazaarLimit.*;
import static io.github.maltenn.skyblockultimate.features.items.BazaarMenusTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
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

class BazaarLimitTest {
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-21T18:48:00Z");
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> trades = new ArrayList<>();
    private final List<Map<String, Object>> crossings = new ArrayList<>();

    @BeforeEach
    void start() {
        var module = new GeneratedModule().modules().iterator().next();
        var features = module.features().stream().filter(f -> List.of("items.bazaar_limit",
                "items.bazaar_watch", "items.bazaar_reorder").contains(f.id().value())).toList();
        game = ReplayHarness.withServices(folder, () -> now,
                new ModuleDescriptor(module.id(), module.dependsOn(), features)).showNotices();
        settings = game.kernel().settings();
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        values.observe(ValueKey.of("sbu.alert.line", String.class), text -> text.ifPresent(lines::add));
        var triggers = game.services().triggers();
        triggers.listen(Id.of("items.bazaar_traded"), trades::add);
        triggers.listen(Id.of("items.bazaar_limit_near"), crossings::add);
        triggers.listen(Id.of("items.bazaar_limit_reached"), crossings::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void buy(String price) {
        chat("[Bazaar] Bought 1x Coal for " + price + " coins!");
    }

    private boolean panel(Menu menu) {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        return panels.update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer())).width() > 0;
    }

    private void absent() {
        for (var key : List.of(USED, LEFT, PERCENT, RESETS, CARD)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void bothSidesAndKinds() {
        profile(1);
        absent();
        chat("[Bazaar] Bought 1x Small Storage for 3,999.5 coins!");
        chat("[Bazaar] Sold 1x Coal for 4.2 coins!");
        chat("[Bazaar] Buy Order Setup! 1x Coal for 4.4 coins.");
        chat("[Bazaar] Sell Offer Setup! 447,199x Spider Essence for 486,999,711 coins.");
        chat("[Bazaar] Order Flipped! 5x Coal for 13.0 coins of total expected profit.");
        chat("[Bazaar] Claimed 64x Wheat worth 320 coins bought at 5 coins each!");
        chat("[Bazaar] Cancelled! Refunded 326.4 coins from cancelling Buy Order!");
        buy("0");
        assertEquals(487003719L, values.get(USED).orElseThrow());
        assertEquals(14512996281L, values.get(LEFT).orElseThrow());
        assertEquals(487003719.1 / 150000000, values.get(PERCENT).orElseThrow(), 1e-8);
        assertEquals(18720, values.get(RESETS).orElseThrow());
        assertEquals(List.of("buy", "sell", "buy", "sell"), trades.stream().map(t -> t.get("side")).toList());
        assertEquals(List.of("instant", "instant", "order", "order"), trades.stream().map(t -> t.get("kind")).toList());
        assertEquals("Spider Essence", trades.getLast().get("item"));
        assertEquals(447199L, trades.getLast().get("amount"));
        var card = values.get(CARD).orElseThrow();
        assertEquals(4003.9, card.day().bought(), 1e-6);
        assertEquals(486999715.2, card.day().sold(), 1e-6);
        String text = card.draw().toString();
        for (String word : List.of("% used", "Left", "resets in 5h 12m", "bought", "sold")) {
            assertTrue(text.contains(word), word);
        }
        assertFalse(text.contains("Not counted"));
        now = now.plusSeconds(60);
        game.ticks(1200);
        assertEquals(18660, values.get(RESETS).orElseThrow());
    }

    @Test
    void compactHudKeepsCountdownAndDetailsFit() {
        var box = (Element.Box) BazaarLimitCard.preview().draw();
        String compact = new ElementLayout(new FixedWidthMeasurer(), 2, false).folded(box).toString();
        assertTrue(compact.contains("resets in 5h 12m"));
        assertFalse(compact.contains("bought"));
        String expanded = new ElementLayout(new FixedWidthMeasurer(), 4, true).folded(box).toString();
        assertTrue(expanded.contains("Not counted"));
        assertTrue(expanded.contains("bought"));
    }

    @Test
    void sidebarRollsTheDayWithHudOff() {
        profile(1);
        buy("25");
        now = Instant.parse("2026-12-22T00:00:00Z");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("10:40pm ☽"))));
        absent();
        buy("30");
        assertEquals(30L, values.get(USED).orElseThrow());
    }

    @Test
    void switchedOnAgainRestoresTheDayAndCountdown() {
        profile(1);
        buy("25");
        var enabled = Setting.toggle("items.bazaar_limit.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        absent();
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertEquals(25L, values.get(USED).orElseThrow());
        long before = values.get(RESETS).orElseThrow();
        now = now.plusSeconds(60);
        game.ticks(1200);
        assertEquals(before - 60, values.get(RESETS).orElseThrow());
    }

    @Test
    void visibilityAndDisable() {
        profile(1);
        var product = menu("Farming ➜ Wheat");
        buy("1B");
        assertFalse(panel(product));
        settings.set(PANEL_FROM, 0L);
        assertTrue(panel(product));
        assertFalse(panel(menu("Storage")));
        settings.set(PANEL, false);
        assertFalse(panel(product));
        settings.set(PANEL, true);
        settings.set(PANEL_FROM, 10L);
        buy("500M");
        assertTrue(panel(product));
        settings.set(Setting.toggle("items.bazaar_limit.enabled", true), false);
        game.kernel().features().refresh();
        absent();
        assertFalse(panel(product));
    }

    @Test
    void alertsSurviveRestartAndRearmWhenRaised() {
        profile(1);
        settings.set(LIMIT, 1L);
        buy("800M");
        buy("1");
        assertEquals(List.of("Bazaar limit 80% used · 200M left"), lines);
        assertEquals(Map.of("percent", 80.0, "left", 200000000L), crossings.getFirst());
        buy("200M");
        buy("1");
        game.readLines();
        assertEquals("Bazaar limit reached · resets in 5h 12m", lines.getLast());
        assertEquals(Map.of("used", 1000000001L, "resets_seconds", 18720L), crossings.getLast());
        assertEquals(2, game.alerts().size());
        game.services().flush();
        healthy();
        start();
        settings.set(LIMIT, 1L);
        profile(1);
        buy("1");
        assertEquals(1000000003L, values.get(USED).orElseThrow());
        assertEquals(2, crossings.size());
        assertEquals(2, lines.size());
        settings.set(LIMIT, 2L);
        settings.set(SOUND, false);
        buy("600M");
        buy("400M");
        assertEquals(4, crossings.size());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void singleJumpAndMidnightWithoutMenus() {
        profile(1);
        settings.set(LIMIT, 1L);
        buy("3B");
        assertEquals(1, lines.size());
        assertEquals(1, crossings.size());
        assertEquals(2147483647L, crossings.getFirst().get("used"));
        assertEquals(0L, values.get(LEFT).orElseThrow());
        assertEquals(3e9, trades.getFirst().get("coins"));
        assertEquals(2147483647.0, trades.getFirst().get("counted"));
        assertTrue(values.get(CARD).orElseThrow().draw().toString().contains("Not counted"));
        now = Instant.parse("2026-12-22T00:00:00Z");
        game.ticks(1200);
        absent();
        settings.set(WARN, 0L);
        buy("900M");
        assertEquals(1, crossings.size());
        buy("100M");
        assertEquals(2, crossings.size());
        assertEquals(86400L, values.get(RESETS).orElseThrow());
    }

    @Test
    void anonymousTradesAreMergedOnce() {
        buy("15");
        profile(1);
        buy("20");
        profile(2);
        assertEquals(35, values.get(USED).orElseThrow(), "one allowance for every profile");
        buy("40");
        profile(1);
        assertEquals(75, values.get(USED).orElseThrow());
        assertEquals(3, trades.size());
        game.services().flush();
        healthy();
        start();
        profile(1);
        assertEquals(75, values.get(USED).orElseThrow(), "saved with each profile");
        buy("5");
        profile(2);
        assertEquals(80, values.get(USED).orElseThrow());
    }

    @Test
    void anotherProfileWithoutATradeRemembersTheDayAcrossARestart() {
        profile(1);
        buy("15");
        profile(2);
        game.services().flush();
        healthy();
        start();
        profile(2);
        assertEquals(15, values.get(USED).orElseThrow());
    }

    @Test
    void anotherProfileThatNeverSawTheTradesKnowsThemAfterARestart() {
        profile(1);
        buy("15");
        game.services().flush();
        healthy();
        start();
        profile(2);
        assertEquals(15, values.get(USED).orElseThrow());
        game.warp("mini7", "garden", "Banana", "00000000-0000-0000-0000-000000000002");
        buy("5");
        profile(1);
        assertEquals(20, values.get(USED).orElseThrow());
    }

    @Test
    void aDaySavedPerProfileByAnOlderVersionStillCounts() {
        profile(1);
        game.services().trackers().tracker(Id.of("items.bazaar_limit")).setLabel("day", "2026-12-21|40.0|2.0|3|0.0|0");
        game.services().flush();
        healthy();
        start();
        profile(1);
        assertEquals(42, values.get(USED).orElseThrow());
        profile(2);
        assertEquals(42, values.get(USED).orElseThrow());
    }

    @Test
    void setupHasThreeIndependentListeners() {
        profile(1);
        game.prices().name("WHEAT", "Wheat");
        var orders = menu("Your Bazaar Orders", button("BUY Wheat", "Order amount: 64x", "Price per unit: 5.1 coins"));
        var options = menu("Order options", button("Cancel Order", "64x missing items."));
        for (Menu m : List.of(orders, options)) {
            game.kernel().events().post(new MenuChanged(Optional.of(m), Optional.empty()));
            game.kernel().events().post(new MenuChanged(Optional.empty(), Optional.of(m)));
        }
        chat("[Bazaar] Cancelled! Refunded 326.4 coins from cancelling Buy Order!");
        assertTrue(values.get(BazaarReorder.ITEM).isPresent());
        chat("[Bazaar] Buy Order Setup! 64x Wheat for 320 coins!");
        assertTrue(values.get(BazaarReorder.ITEM).isEmpty());
        assertEquals(320, values.get(USED).orElseThrow());
        assertEquals(320, values.get(BazaarWatch.COINS).orElseThrow());
    }
}
