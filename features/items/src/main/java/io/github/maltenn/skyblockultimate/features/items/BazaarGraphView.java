package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.PricePoint;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.DepthBook.Level;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

record BazaarGraphView(String id, String title, List<Element> rows, boolean downloaded, Instant fetched,
                       BazaarFreshness initial, Double change, Double spread, Long buyDepth, Long sellDepth) {
    Element panel() {
        return panel(initial.display(), true);
    }

    Element panel(BazaarFreshness.Display display, boolean showRefresh) {
        if (rows.isEmpty()) return Element.EMPTY;
        Element chip = downloaded && !display.chip().isEmpty()
                ? Ui.chip(display.chip(), display.chipTone()) : Element.EMPTY;
        Element header = Ui.header(id, title, chip);
        if (!downloaded || !showRefresh || display.row().isEmpty()) return Ui.card(header, rows);
        var body = new ArrayList<>(rows);
        body.add(Ui.row("Refresh", display.row(), display.rowTone()));
        return Ui.card(header, body);
    }

    record Options(String window, boolean buy, boolean history, int rows, long freshMinutes, boolean volume) {
        Duration span() {
            return Duration.ofHours(switch (window) {
                case "6h" -> 6;
                case "7d" -> 168;
                default -> 24;
            });
        }
    }

    record Chart(double first, double last, double low, double high, int points, boolean gaps, double[] columns) {
        double change() { return percent(last - first, first); }
        String signed() { return (change() > 0 ? "+" : "") + Format.shortNumber(change()) + "%"; }
        Tone tone() { return change() > 0 ? Tone.SUCCESS : change() < 0 ? Tone.DANGER : Tone.NEUTRAL; }

        Element.Flow plot() {
            var bars = new ArrayList<Element>();
            int width = 160 / columns.length - 1;
            for (double p : columns) {
                if (Double.isNaN(p)) {
                    bars.add(new Element.Spacer(width, 1));
                } else {
                    int height = high == low ? 12 : Math.max(1, (int) Math.round(24 * (p - low) / (high - low)));
                    bars.add(new Element.Bar(1f, width, height, tone().color(), ThemeTokens.BAR_TRACK));
                }
            }
            return new Element.Flow(true, bars, 1, Align.END);
        }

        void append(List<Element> rows, String window) {
            rows.add(Ui.flat(Span.of(window + " · " + Format.coins(first) + " → " + Format.coins(last)
                    + " · " + signed(), tone().text())));
            rows.add(plot());
            rows.add(Ui.row("High", Format.coins(high)));
            rows.add(Ui.row("Low", Format.coins(low)));
            if (gaps) rows.add(Ui.hint("Points " + points));
        }
    }

    private static double percent(double part, double base) {
        return Math.round(part / base * 1000) / 10.0;
    }

    /** Index by wall-clock slots so even leading and trailing offline time stays blank. */
    static Chart chart(List<PricePoint> points, Duration span, boolean buy, Instant now) {
        if (points.size() < 3) return null;
        int step = span.toHours() == 6 ? 300 : 3600;
        int slots = (int) (span.toSeconds() / step);
        long start = Math.floorDiv(now.getEpochSecond(), step) + (step == 300 ? 1 : 0) - slots;
        double[] samples = new double[slots];
        double first = 0, last = 0;
        int count = 0;
        for (PricePoint point : points) {
            double price = buy ? point.buy() : point.sell();
            long index = Math.floorDiv(point.at().getEpochSecond(), step) - start;
            if (index < 0 || index >= slots || !Double.isFinite(price) || price <= 0) continue;
            if (samples[(int) index] == 0) count++;
            samples[(int) index] = price;
            if (first == 0) first = price;
            last = price;
        }
        if (count < 3) return null;
        double[] columns = new double[Math.min(40, slots)];
        double low = Double.POSITIVE_INFINITY, high = 0;
        for (int i = 0; i < columns.length; i++) {
            int from = i * slots / columns.length, end = (i + 1) * slots / columns.length;
            Arrays.sort(samples, from, end);
            while (from < end && samples[from] == 0) from++;
            if (from == end) {
                columns[i] = Double.NaN;
                continue;
            }
            double median = (samples[(from + end - 1) / 2] + samples[(from + end) / 2]) / 2;
            columns[i] = median;
            low = Math.min(low, median);
            high = Math.max(high, median);
        }
        return new Chart(first, last, low, high, count, count < slots, columns);
    }

    static BazaarGraphView build(Menu menu, String id, Prices prices, Options options, OrderBook own, Instant now) {
        var rows = new ArrayList<Element>();
        double buy = prices.bazaarBuy(id).orElse(0);
        double sell = prices.bazaarSell(id).orElse(0);
        Double spread = null;
        if (buy > 0) rows.add(Ui.row("Buy", Format.coins(buy)));
        if (sell > 0) rows.add(Ui.row("Sell", Format.coins(sell)));
        if (buy > 0 && sell > 0) {
            spread = percent(buy - sell, buy);
            rows.add(Ui.row("Spread", Format.coins(buy - sell) + " · " + Format.shortNumber(spread) + "%"));
        }
        var chart = chart(prices.bazaarHistory(id, options.span()), options.span(), options.buy, now);
        if (chart != null && options.history) chart.append(rows, options.window);
        BazaarBook book = prices.bazaarBook(id).orElse(null);
        Long buyDepth = book == null ? null : total(book.buyOrders());
        Long sellDepth = book == null ? null : total(book.sellOffers());
        Instant fetched = book == null ? prices.bazaarUpdated().orElse(null) : book.fetched();
        Duration age = fetched == null ? null : Duration.between(fetched, now);
        boolean downloaded = !rows.isEmpty();
        if (options.rows > 0) {
            boolean fresh = age != null && age.compareTo(Duration.ofMinutes(options.freshMinutes)) <= 0;
            var bids = side(menu, id, true, now, book, fresh, options.rows);
            var asks = side(menu, id, false, now, book, fresh, options.rows);
            boolean live = bids.live || asks.live;
            // A stale snapshot is a fallback only when the entire page lacks live levels.
            if (live && !fresh) {
                if (!bids.live) bids = new Side(List.of(), false);
                if (!asks.live) asks = new Side(List.of(), false);
            }
            long max = Math.max(bids.total(), asks.total());
            // Menu panels are measured unbounded. Reserve room for flex bars even without a chart.
            if (max > 0 && (chart == null || !options.history)) rows.add(new Element.Spacer(144, 0));
            String name = menu.titleDetail().orElse(id);
            ladder(rows, bids.levels, true, max, own, id, name, now);
            ladder(rows, asks.levels, false, max, own, id, name, now);
            if (book != null && (buyDepth > 0 || sellDepth > 0)) {
                downloaded = true;
                rows.add(Ui.row("Depth", Format.shortNumber(buyDepth) + " · " + Format.shortNumber(sellDepth)));
            }
        }
        if (options.volume && book != null) {
            downloaded |= book.instantBuysWeek() > 0 || book.instantSellsWeek() > 0;
            if (book.instantBuysWeek() > 0) rows.add(Ui.row("Bought/week", Format.shortNumber(book.instantBuysWeek())));
            if (book.instantSellsWeek() > 0) rows.add(Ui.row("Sold/week", Format.shortNumber(book.instantSellsWeek())));
        }
        var initial = BazaarFreshness.at(fetched, prices.bazaarRefresh().orElse(null), now);
        return new BazaarGraphView(id, menu.titleDetail().orElse(id), List.copyOf(rows), downloaded, fetched,
                initial, chart == null ? null : chart.change(), spread, buyDepth, sellDepth);
    }

    private static long total(List<BazaarBook.Level> levels) {
        return levels.stream().mapToLong(BazaarBook.Level::amount).reduce(0, DepthBook::sum);
    }

    record Side(List<Level> levels, boolean live) {
        long total() { return levels.stream().mapToLong(Level::amount).reduce(0, DepthBook::sum); }
    }

    static Side side(Menu menu, String id, boolean buy, Instant now, BazaarBook book, boolean fresh, int limit) {
        var live = TopOrdersReader.read(menu, id, buy, now.toEpochMilli());
        var levels = new ArrayList<Level>();
        live.ifPresent(depth -> levels.addAll(depth.levels().subList(0, Math.min(limit, depth.levels().size()))));
        if (book != null && (live.isEmpty() || fresh)) {
            for (var level : buy ? book.buyOrders() : book.sellOffers()) {
                if (levels.size() >= limit) break;
                double price = level.pricePerUnit();
                if (levels.isEmpty() || (buy ? price < levels.getLast().price() : price > levels.getLast().price()))
                    levels.add(new Level(price, level.amount(), level.orders()));
            }
        }
        return new Side(levels, live.isPresent());
    }

    private static void ladder(List<Element> rows, List<Level> levels, boolean buy, long max,
                               OrderBook own, String id, String name, Instant now) {
        if (levels.isEmpty()) return;
        rows.add(Ui.line(buy ? "Buy orders" : "Sell offers"));
        Tone tone = buy ? Tone.SUCCESS : Tone.INFO;
        long cumulative = 0;
        for (Level level : levels) {
            cumulative = DepthBook.sum(cumulative, level.amount());
            var cells = new ArrayList<Element>();
            cells.add(Ui.value(Format.coins(level.price())));
            cells.add(new Element.Flex(new Element.Bar((float) cumulative / max, 0, 3, tone.color(), ThemeTokens.BAR_TRACK), 1));
            cells.add(Ui.line(Format.shortNumber(level.amount()) + " · " + level.orders()));
            if (own.orders.stream().anyMatch(o -> o.buy == buy && !o.full && o.remaining() > 0
                    && o.expiresAt > now.toEpochMilli()
                    && (o.id.isBlank() ? o.product.equalsIgnoreCase(name) : o.id.equalsIgnoreCase(id))
                    && Math.abs(o.price - level.price()) <= 0.1 + Math.ulp(level.price())))
                cells.add(Ui.chip("You", Tone.ACCENT));
            rows.add(new Element.Flow(true, cells, 4, Align.CENTER));
        }
    }
}
