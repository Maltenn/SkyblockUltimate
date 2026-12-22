package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.BazaarGraphView.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook.Level;
import io.github.maltenn.skyblockultimate.api.price.PricePoint;
import io.github.maltenn.skyblockultimate.api.price.Prices.Refresh;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BazaarGraphViewTest {
    static final Instant NOW = Instant.parse("2026-12-21T12:00:00Z");
    static final Duration DAY = Duration.ofDays(1);
    static final Menu PAGE = new Menu("bazaar_item", "Farming ➜ Wheat", Optional.of("Wheat"), 36, List.of());
    static final Options OPTIONS = new Options("24h", false, true, 5, 15, true);
    static final BazaarBook BOOK = new BazaarBook(List.of(new Level(6, 10, 1), new Level(4, 20, 2)),
            List.of(new Level(7, 60, 1)), 0, 5100, NOW.minusSeconds(240));
    static final List<PricePoint> POINTS = List.of(point(5, 10), point(3, 8), point(2, 11));

    static PricePoint point(int hours, double price) {
        return new PricePoint(NOW.minusSeconds(hours * 3600L), 20, price);
    }

    @Test void chartThresholdGapsSignsAndHeights() {
        assertNull(chart(POINTS.subList(0, 2), DAY, false, NOW));
        assertNull(chart(List.of(point(4, 1), point(3, Double.NaN), point(1, 3)), DAY, false, NOW));
        var up = chart(POINTS, DAY, false, NOW);
        assertEquals("+10%", up.signed());
        assertEquals(Tone.SUCCESS, up.tone());
        assertTrue(up.gaps());
        var columns = up.plot().children();
        assertInstanceOf(Element.Spacer.class, columns.get(20));
        assertEquals(1, ((Element.Bar) columns.get(21)).height());
        assertEquals(24, ((Element.Bar) columns.get(22)).height());
        var flat = chart(POINTS, DAY, true, NOW);
        assertEquals(12, ((Element.Bar) flat.plot().children().get(22)).height());
        assertEquals("0%", flat.signed());
        var down = chart(List.of(point(4, 10), point(3, 9), point(1, 7)), DAY, false, NOW);
        assertEquals("-30%", down.signed());
        assertEquals(Tone.DANGER, down.tone());
    }

    @Test void weeklyBucketsRejectSingleSpikes() {
        var week = chart(List.of(point(168, 8), point(167, 99999), point(166, 10),
                point(13, 7), point(12, 6), point(11, 5)), Duration.ofDays(7), false, NOW);
        assertEquals(40, week.columns().length);
        assertEquals(10, week.high());
        assertEquals(6, week.low());
    }

    @Test void pageOverridesFeedAndFreshOnlyBeyondLast() {
        var live = new Menu(PAGE.type(), PAGE.title(), PAGE.titleDetail(), 36, List.of(
                new MenuItem(10, "paper", Optional.empty(), 1, "Create Buy Order",
                        List.of("- 5.1 coins each | 64x from 1 offer"))));
        var bids = side(live, "W", true, NOW, BOOK, true, 5);
        assertTrue(bids.live());
        assertEquals(List.of(new DepthBook.Level(5.1, 64, 1), new DepthBook.Level(4, 20, 2)), bids.levels());
        assertEquals(1, side(live, "W", true, NOW, BOOK, false, 5).levels().size());
        assertEquals(1, side(live, "W", true, NOW, BOOK, true, 1).levels().size());
        assertEquals(2, side(PAGE, "W", true, NOW, BOOK, false, 5).levels().size());
        var panel = build(live, "W", new FixedPrices().bazaarBook("W", BOOK), OPTIONS, new OrderBook(), NOW).panel();
        assertTrue(panel.toString().contains("4m"));
        var onlyLore = new FixedPrices().bazaarUpdated(BOOK.fetched())
                .bazaarRefresh(new Refresh(NOW.plusSeconds(50), false, false));
        String lore = build(live, "W", onlyLore, OPTIONS, new OrderBook(), NOW).panel().toString();
        assertTrue(lore.contains("Buy orders"));
        assertFalse(lore.contains("4m"));
        assertFalse(lore.contains("Refresh"));
        onlyLore.bazaar("W", 8, 6);
        String priced = build(live, "W", onlyLore, OPTIONS, new OrderBook(), NOW).panel().toString();
        assertTrue(priced.contains("4m"));
        assertTrue(priced.contains("0:50"));
        var prices = new FixedPrices().bazaarBook("W", BOOK);
        Instant later = NOW.plusSeconds(720);
        String mixed = build(live, "W", prices, OPTIONS, new OrderBook(), later).panel().toString();
        assertFalse(mixed.contains("Sell offers"));
        String fallback = build(PAGE, "W", prices, OPTIONS, new OrderBook(), later).panel().toString();
        assertTrue(fallback.contains("Sell offers"));
        assertTrue(fallback.contains("16m"));
        assertTrue(fallback.contains(Tone.WARNING.text().toString()));
    }

    @Test void cumulativeScaleOwnSideAndRows() {
        var prices = new FixedPrices().bazaar("W", 100, 87.7).bazaarBook("W", BOOK).bazaarHistory("W", DAY, POINTS);
        var own = new OrderBook();
        own.orders.add(new OrderBook.Tracked(true, "Wheat", 1, 6.1, NOW.toEpochMilli()));
        own.orders.add(new OrderBook.Tracked(true, "Wheat", 1, 7, NOW.toEpochMilli()));
        own.orders.add(new OrderBook.Tracked(true, "Coal", 1, 4, NOW.toEpochMilli()));
        var panel = build(PAGE, "W", prices, OPTIONS, own, NOW).panel();
        String text = panel.toString();
        assertTrue(text.contains("12.3 · 12.3%"));
        assertTrue(text.contains("4m"));
        assertTrue(text.contains("Points 3"));
        assertTrue(text.contains("Bought/week"));
        assertFalse(text.contains("Sold/week"));
        assertTrue(text.contains("You"));
        assertEquals(text.indexOf("You"), text.lastIndexOf("You"));
        var body = (Element.Flow) ((Element.Box) panel).child();
        var shares = body.children().stream().filter(Element.Flow.class::isInstance).map(Element.Flow.class::cast)
                .flatMap(row -> row.children().stream()).filter(Element.Flex.class::isInstance)
                .map(Element.Flex.class::cast).map(Element.Flex::child).filter(Element.Bar.class::isInstance)
                .map(Element.Bar.class::cast).map(Element.Bar::progress).toList();
        assertEquals(List.of(1f / 6, 0.5f, 1f), shares);
    }

    @Test void unknownAndZeroAreQuiet() {
        var prices = new FixedPrices().bazaar("W", 0, 0);
        var view = build(PAGE, "W", prices, OPTIONS, new OrderBook(), NOW);
        assertSame(Element.EMPTY, view.panel());
        assertNull(view.spread());
        assertNull(view.sellDepth());
        assertNull(view.change());
        prices.bazaar("W", 5, 0);
        String text = build(PAGE, "W", prices, OPTIONS, new OrderBook(), NOW).panel().toString();
        assertFalse(text.contains("Sell"));
        assertFalse(text.contains("Spread"));
    }
}
