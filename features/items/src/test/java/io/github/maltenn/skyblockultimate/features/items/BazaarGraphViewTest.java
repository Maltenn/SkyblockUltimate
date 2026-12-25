package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.BazaarGraphView.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.ItemTip;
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
import java.util.ArrayList;
import java.util.IdentityHashMap;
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
        var tips = new IdentityHashMap<Element, ItemTip>();
        var columns = up.plot(tips).children();
        assertInstanceOf(Element.Spacer.class, columns.get(20));
        assertEquals(1, bar(columns.get(21)).height());
        assertEquals(24, bar(columns.get(22)).height());
        assertEquals(3, tips.size());
        var tip = tips.get(columns.get(22));
        assertEquals("§b1h 30m ago", tip.name());
        assertEquals(List.of("Buy §f20", "Sell §f11"), tip.lore());
        var flat = chart(POINTS, DAY, true, NOW);
        assertEquals(12, bar(flat.plot(tips).children().get(22)).height());
        assertEquals("0%", flat.signed());
        var down = chart(List.of(point(4, 10), point(3, 9), point(1, 7)), DAY, false, NOW);
        assertEquals("−30%", down.signed());
        assertEquals(Tone.DANGER, down.tone());
    }

    private static Element.Bar bar(Element column) {
        return (Element.Bar) ((Element.Stack) column).children().get(1);
    }

    private static PricePoint traded(Duration ago, double bought, double sold) {
        return new PricePoint(NOW.minus(ago), 20, 10, bought, sold);
    }

    @Test void volumeColumnsStartAtZero() {
        var chart = chart(List.of(traded(Duration.ofHours(5), 700, 700), traded(Duration.ofHours(3), 1400, Double.NaN),
                traded(Duration.ofHours(2), 2100, 700)), DAY, false, NOW);
        var tips = new IdentityHashMap<Element, ItemTip>();
        var columns = chart.volumePlot(tips).children();
        assertEquals(6, bar(columns.get(19)).height());
        assertEquals(12, bar(columns.get(22)).height());
        assertEquals(List.of("Buy §f20", "Sell §f10", "Bought/day §f300", "Sold/day §f100",
                "Average of the 7 days before"), tips.get(columns.get(22)).lore());
        var rows = new ArrayList<Element>();
        chart.append(rows, "24h", true, tips);
        assertTrue(rows.toString().contains("400 · +100%"));
        int all = rows.size();
        rows.clear();
        chart.append(rows, "24h", false, tips);
        assertEquals(all - 2, rows.size());
        rows.clear();
        chart(POINTS, DAY, false, NOW).append(rows, "24h", true, tips);
        assertFalse(rows.toString().contains("Traded/day"));
    }

    @Test void monthInDays() {
        var month = chart(List.of(traded(Duration.ofDays(30), 7, 7), traded(Duration.ofDays(9), 7, 7),
                traded(Duration.ofDays(1), 7, 7)), Duration.ofDays(30), false, NOW);
        assertEquals(30, month.columns().length);
        assertEquals("§b30d ago", month.details().getFirst().tip().name());
        assertEquals("§b24h ago", month.details().getLast().tip().name());
    }

    @Test void weeklyBucketsRejectSingleSpikes() {
        var week = chart(List.of(point(168, 8), point(167, 99999), point(166, 10),
                point(13, 7), point(12, 6), point(11, 5)), Duration.ofDays(7), false, NOW);
        assertEquals(36, week.columns().length);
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
        var panel = build(live, "W", new FixedPrices().bazaarBook("W", BOOK), OPTIONS, new OrderBook(), NOW, 0.0125).panel();
        assertTrue(panel.toString().contains("4m"));
        var onlyLore = new FixedPrices().bazaarUpdated(BOOK.fetched())
                .bazaarRefresh(new Refresh(NOW.plusSeconds(50), false, false));
        String lore = build(live, "W", onlyLore, OPTIONS, new OrderBook(), NOW, 0.0125).panel().toString();
        assertTrue(lore.contains("Buy orders"));
        assertFalse(lore.contains("4m"));
        assertFalse(lore.contains("Refresh"));
        onlyLore.bazaar("W", 8, 6);
        String priced = build(live, "W", onlyLore, OPTIONS, new OrderBook(), NOW, 0.0125).panel().toString();
        assertTrue(priced.contains("4m"));
        assertTrue(priced.contains("0:50"));
        var prices = new FixedPrices().bazaarBook("W", BOOK);
        Instant later = NOW.plusSeconds(720);
        String mixed = build(live, "W", prices, OPTIONS, new OrderBook(), later, 0.0125).panel().toString();
        assertFalse(mixed.contains("Sell offers"));
        String fallback = build(PAGE, "W", prices, OPTIONS, new OrderBook(), later, 0.0125).panel().toString();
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
        var panel = build(PAGE, "W", prices, OPTIONS, own, NOW, 0.0125).panel();
        String text = panel.toString();
        assertTrue(text.contains("12.3 · 12.3%"));
        assertTrue(text.contains("4m"));
        assertTrue(text.contains("Some prices missing"));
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

    private static Element.Flow flip(FixedPrices prices, double tax, List<String> lore) {
        var view = build(PAGE, "W", prices, OPTIONS, new OrderBook(), NOW, tax);
        assertEquals(1, view.tips().size());
        var row = view.tips().entrySet().iterator().next();
        assertEquals(lore, row.getValue().lore());
        assertTrue(view.rows().stream().anyMatch(r -> r == row.getKey()));
        return (Element.Flow) row.getKey();
    }

    @Test void theFlipTakesTheTaxAndTheBetterBuyer() {
        var prices = new FixedPrices().bazaar("W", 1000, 900);
        String row = flip(prices, 0.0125, List.of("Buy order §f900", "Sell offer §f1k§7, 987.5 after tax")).toString();
        assertTrue(row.contains("Flip after tax") && row.contains("+87.5 · 9.7%"), row);
        assertTrue(row.contains(Tone.SUCCESS.text().toString()), row);
        row = flip(prices, 0.12, List.of("Buy order §f900", "Sell offer §f1k§7, 880 after tax")).toString();
        assertTrue(row.contains("−20 · −2.2%") && row.contains(Tone.WARNING.text().toString()), row);
        prices.npc("W", 950);
        assertTrue(flip(prices, 0.0125, List.of("Buy order §f900", "Sell offer §f1k§7, 987.5 after tax"))
                .toString().contains("Flip after tax"), "the NPC pays less than an offer leaves");
        row = flip(prices, 0.12, List.of("Buy order §f900", "NPC pays §f950")).toString();
        assertTrue(row.contains("Flip to NPC") && row.contains("+50 · 5.6%"), row);
    }

    private static boolean flips(FixedPrices prices, long soldWeek, long boughtWeek) {
        prices.bazaarBook("W", new BazaarBook(List.of(new Level(900, 1, 1)), List.of(new Level(1000, 1, 1)),
                soldWeek, boughtWeek, NOW));
        return build(PAGE, "W", prices, OPTIONS, new OrderBook(), NOW, 0.0125).panel().toString().contains("Flip");
    }

    /** Two lonely orders far apart are a spread, but nobody fills either side of a flip. */
    @Test void aThinBookPromisesNoFlip() {
        var prices = new FixedPrices().bazaar("W", 1000, 900);
        assertTrue(flips(prices, THIN, THIN));
        assertFalse(flips(prices, THIN - 1, 90_000), "nobody sells into the buy order");
        assertFalse(flips(prices, 90_000, THIN - 1), "nobody buys the sell offer");
        assertFalse(flips(prices, 0, 0));
        // To an NPC only the buy order has to fill.
        prices.npc("W", 995);
        assertTrue(flips(prices, THIN, 0));
        assertFalse(flips(prices, THIN - 1, 0));
        String text = build(PAGE, "W", prices, OPTIONS, new OrderBook(), NOW, 0.0125).panel().toString();
        assertTrue(text.contains("Spread"), "the spread itself is a fact");
    }

    @Test void unknownAndZeroAreQuiet() {
        var prices = new FixedPrices().bazaar("W", 0, 0);
        var view = build(PAGE, "W", prices, OPTIONS, new OrderBook(), NOW, 0.0125);
        assertSame(Element.EMPTY, view.panel());
        assertNull(view.spread());
        assertNull(view.sellDepth());
        assertNull(view.change());
        prices.bazaar("W", 5, 0);
        String text = build(PAGE, "W", prices, OPTIONS, new OrderBook(), NOW, 0.0125).panel().toString();
        assertFalse(text.contains("Sell"));
        assertFalse(text.contains("Spread") || text.contains("Flip"));
    }
}
