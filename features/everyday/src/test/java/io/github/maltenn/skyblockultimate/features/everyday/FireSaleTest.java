package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class FireSaleTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Instant now = Instant.EPOCH;
    private final List<String> fired = new ArrayList<>();
    private final List<Map<String, Object>> payloads = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("fire_sale.")) {
                fired.add(id.value());
                payloads.add(fields);
            }
        });
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void tab(String... lines) {
        var entries = new ArrayList<GameText>();
        entries.add(GameText.of("Info"));
        for (String line : lines) entries.add(GameText.of(line));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries));
    }

    private void warp(String mode) {
        game.warp("mini2", mode, "Apple", "12345678-1234-1234-1234-123456789012");
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private Object value(String key) {
        return game.session().values().get(Id.of("fire_sale." + key)).orElse(null);
    }

    private Element card() {
        return game.hud().widget(Id.of("everyday.fire_sale")).content().apply(game.session().values());
    }

    private List<String> notices() {
        return game.services().alerts().log().since(0).stream()
                .filter(e -> e.feature().equals("everyday.fire_sale"))
                .map(e -> e.kind() + " " + e.text()).toList();
    }

    @Test
    void quietByDefaultEvenAtStart() {
        assertFalse(game.hud().widget(Id.of("everyday.fire_sale")).shownByDefault());
        assertEquals(Element.EMPTY, card());
        tab("Fire Sales: (1)", " Starts in: 45h");
        assertEquals(false, value("active"));
        assertEquals(false, value("happening"));
        assertTrue(card().toString().contains("in ~45h"));
        warp("combat_3");
        tab();
        advance(3600);
        assertEquals(158400L, value("starts_seconds"));
        assertTrue(card().toString().contains("in ~44h"));
        assertTrue(fired.isEmpty());
        warp("hub");
        tab("Fire Sales: (1)", " Starts in: 9m 30s");
        assertEquals(true, value("happening"));
        assertTrue(card().toString().contains("in 9m 30s"));
        tab("Fire Sales: (2)", " Sled Penguin: 1256/3k");
        assertEquals(List.of("fire_sale.started"), fired);
        assertEquals(Map.of("count", 2L), payloads.getFirst());
        assertTrue(notices().isEmpty());
        assertTrue(card().toString().contains("1,256 left of 3,000"));
        assertTrue(card().toString().contains("2 items"));
        assertEquals(true, value("active"));
        assertNull(value("starts_seconds"));
        advance(1500);
        assertEquals(false, value("happening"));
        assertTrue(card().toString().contains("Seen 25m ago"));
        advance(21600);
        assertEquals(Element.EMPTY, card());
        assertNull(value("item"));
    }

    @Test
    void oneNoticeWhenAlreadyLowAndNoneWhenSoldOut() {
        game.kernel().settings().set(FireSale.WATCH, "peng, hat");
        tab("Fire Sales: (2)", " Sled Penguin: 100/3k", " Top Hat: 0/3k");
        assertEquals(List.of("notice Sled Penguin on sale · 100 of 3,000 left"), notices());
        assertEquals(List.of("fire_sale.watched", "fire_sale.low"), fired);
    }

    @Test
    void alertsAndRulesOnceAcrossWarps() {
        var settings = game.kernel().settings();
        settings.set(FireSale.WATCH, " , Hat, pENg ");
        settings.set(FireSale.ALERT_START, true);
        tab("Fire Sales: (1)", " Starts in: 45h");
        tab("Fire Sales: (2)", " Star: 2/5", " Sled Penguin: 1256/3k");
        assertEquals("Sled Penguin", value("item"));
        assertEquals(1256L, value("left"));
        assertEquals(3000L, value("total"));
        tab("Fire Sales: (2)", " Sled Penguin: 1255/3k");
        advance(121);
        tab("Fire Sales: (2)", " Sled Penguin: 290/3k");
        assertEquals(true, value("happening"));
        warp("combat_3");
        assertEquals(290L, value("left"));
        warp("hub");
        tab("Fire Sales: (2)", " Sled Penguin: 290/3k");
        assertEquals(List.of("fire_sale.started", "fire_sale.watched", "fire_sale.low"), fired);
        assertEquals(Map.of("item", "Sled Penguin", "left", 290L, "total", 3000L), payloads.getLast());
        assertEquals(List.of("notice Sled Penguin · 290 left", "notice Sled Penguin on sale · 1,256 of 3,000 left",
                "notice Fire Sale started"), notices());
        tab("Fire Sales: (1)", " Starts in: 1m");
        tab("Fire Sales: (1)", " Sled Penguin: 300/3k");
        assertEquals(6, fired.size());
    }

    @Test
    void firstStockCanMatchButNeverStartsAndOffForgets() {
        var settings = game.kernel().settings();
        settings.set(FireSale.ALERT_START, true);
        settings.set(FireSale.WATCH, "penguin");
        try (var mode = game.session().values().publish(DisplayMasks.STREAMER)) {
            mode.set(true);
            tab("Fire Sales: (2)", " Sled Penguin: /3k", " Unknown");
            assertNull(value("left"));
            assertEquals(1L, value("unread"));
            assertEquals(List.of("fire_sale.watched"), fired);
            assertEquals(List.of("notice Sled Penguin on sale"), notices());
            assertTrue(card().toString().contains("Sled Penguin"));
            settings.set(FireSale.LOW_PERCENT, 0L);
            tab("Fire Sales: (2)", " Sled Penguin: 1/3k");
            assertNull(value("unread"));
            assertEquals(1, fired.size());
            tab();
            settings.set(FireSale.ENABLED, false);
            game.kernel().features().refresh();
            assertNull(value("item"));
            settings.set(FireSale.ENABLED, true);
            game.kernel().features().refresh();
            assertEquals(Element.EMPTY, card());
            assertNull(value("count"));
        }
    }
}
