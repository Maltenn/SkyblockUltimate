package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.PricePoint;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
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
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

record BazaarGraphView(String id, String title, List<Element> rows, boolean downloaded, Instant fetched,
                       BazaarFreshness initial, Double change, Double spread, Long buyDepth, Long sellDepth,
                       Map<Element, ItemTip> tips) {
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
        body.add(Ui.row("Prices update", display.row(), display.rowTone()));
        return Ui.card(header, body);
    }

    record Options(String window, boolean buy, boolean history, int rows, long freshMinutes, boolean volume) {
        Duration span() {
            return Duration.ofHours(switch (window) {
                case "6h" -> 6;
                case "7d" -> 168;
                case "30d" -> 720;
                default -> 24;
            });
        }
    }

    /** Every window's chart fits this. Beside a menu with tabs at GUI scale 4 a card has 131 pixels inside,
     *  and a panel leaves out a chart that is wider. */
    private static final int CHART_WIDTH = 120;
    private static final int MOST_COLUMNS = 36;

    record Chart(double first, double last, double low, double high, int points, boolean gaps, double[] columns,
                 List<Column> details) {
        double change() { return percent(last - first, first); }
        String signed() { return (change() > 0 ? "+" : "") + Format.shortNumber(change()) + "%"; }
        Tone tone() { return change() > 0 ? Tone.SUCCESS : change() < 0 ? Tone.DANGER : Tone.NEUTRAL; }

        Element.Flow plot(Map<Element, ItemTip> tips) {
            double[] heights = new double[columns.length];
            for (int i = 0; i < heights.length; i++)
                heights[i] = high == low ? 12 : Math.max(1, 24 * (columns[i] - low) / (high - low));
            return bars(heights, 24, tone(), tips);
        }

        /** Units traded in the week before each column, from zero, so a column twice as high is twice the trade. */
        Element.Flow volumePlot(Map<Element, ItemTip> tips) {
            double most = details.stream().mapToDouble(Column::week).max().orElse(0);
            double[] heights = details.stream()
                    .mapToDouble(c -> c.week() > 0 ? Math.max(1, 12 * c.week() / most) : Double.NaN).toArray();
            return bars(heights, 12, Tone.INFO, tips);
        }

        /** Every column answers over its whole height and its gap, so the pointer never falls between two. */
        private Element.Flow bars(double[] heights, int full, Tone tone, Map<Element, ItemTip> tips) {
            var cells = new ArrayList<Element>();
            int width = CHART_WIDTH / heights.length;
            for (int i = 0; i < heights.length; i++) {
                var room = new Element.Spacer(width, full);
                if (Double.isNaN(heights[i])) {
                    cells.add(room);
                    continue;
                }
                var cell = new Element.Stack(List.of(room, new Element.Bar(1f, width - 1, Math.round(heights[i]),
                        tone.color(), ThemeTokens.BAR_TRACK)), Anchor.BOTTOM_LEFT);
                tips.put(cell, details.get(i).tip());
                cells.add(cell);
            }
            return new Element.Flow(true, cells, 0, Align.END);
        }

        void append(List<Element> rows, String window, boolean volume, Map<Element, ItemTip> tips) {
            // The change comes first: a narrow panel cuts the end.
            rows.add(Ui.flat(Span.of(window + " · " + signed() + " · " + Format.coins(first) + " → "
                    + Format.coins(last), tone().text())));
            rows.add(plot(tips));
            rows.add(Ui.row("High", Format.coins(high)));
            rows.add(Ui.row("Low", Format.coins(low)));
            var weeks = details.stream().mapToDouble(Column::week).filter(w -> w > 0).toArray();
            if (volume && weeks.length >= 3) {
                double last = weeks[weeks.length - 1], move = percent(last - weeks[0], weeks[0]);
                rows.add(Ui.row("Traded/day", Format.shortNumber(last / 7) + " · " + (move > 0 ? "+" : "")
                        + Format.shortNumber(move) + "%"));
                rows.add(volumePlot(tips));
            }
            if (gaps) rows.add(Ui.hint("Some prices missing"));
        }
    }

    /** What one column stands for. Prices and week totals are medians, 0 when unknown. */
    record Column(Duration ago, double buy, double sell, double bought, double sold) {
        double week() { return bought + sold; }

        ItemTip tip() {
            var lines = new ArrayList<String>();
            if (buy > 0) lines.add("Buy §f" + Format.coins(buy));
            if (sell > 0) lines.add("Sell §f" + Format.coins(sell));
            if (bought > 0) lines.add("Bought/day §f" + Format.shortNumber(bought / 7));
            if (sold > 0) lines.add("Sold/day §f" + Format.shortNumber(sold / 7));
            if (week() > 0) lines.add("Average of the 7 days before");
            return new ItemTip("", "§b" + age(ago) + " ago", lines);
        }

        private static String age(Duration ago) {
            if (ago.toDays() >= 2) return ago.toDays() + "d" + (ago.toHoursPart() > 0 ? " " + ago.toHoursPart() + "h" : "");
            if (ago.toHours() >= 1) return ago.toHours() + "h" + (ago.toMinutesPart() > 0 ? " " + ago.toMinutesPart() + "m" : "");
            return ago.toMinutes() + "m";
        }
    }

    /** Middle of the positive samples in {@code [from, end)}, 0 without any. Sorts that part. */
    private static double median(double[] samples, int from, int end) {
        Arrays.sort(samples, from, end);
        while (from < end && samples[from] == 0) from++;
        return from == end ? 0 : (samples[(from + end - 1) / 2] + samples[(from + end) / 2]) / 2;
    }

    private static double known(double value) {
        return Double.isFinite(value) && value > 0 ? value : 0;
    }

    private static double percent(double part, double base) {
        return Math.round(part / base * 1000) / 10.0;
    }

    /** Index by wall-clock slots so even leading and trailing offline time stays blank. */
    static Chart chart(List<PricePoint> points, Duration span, boolean buy, Instant now) {
        if (points.size() < 3) return null;
        int step = span.toHours() == 6 ? 300 : span.toDays() > 7 ? 86400 : 3600;
        int slots = (int) (span.toSeconds() / step);
        long start = Math.floorDiv(now.getEpochSecond(), step) + (step == 300 ? 1 : 0) - slots;
        double[] samples = new double[slots];
        double[][] all = new double[4][slots];
        double first = 0, last = 0;
        int count = 0;
        for (PricePoint point : points) {
            double price = buy ? point.buy() : point.sell();
            long index = Math.floorDiv(point.at().getEpochSecond(), step) - start;
            if (index < 0 || index >= slots || !Double.isFinite(price) || price <= 0) continue;
            all[0][(int) index] = known(point.buy());
            all[1][(int) index] = known(point.sell());
            all[2][(int) index] = known(point.boughtWeek());
            all[3][(int) index] = known(point.soldWeek());
            if (samples[(int) index] == 0) count++;
            samples[(int) index] = price;
            if (first == 0) first = price;
            last = price;
        }
        if (count < 3) return null;
        double[] columns = new double[Math.min(MOST_COLUMNS, slots)];
        var details = new ArrayList<Column>();
        double low = Double.POSITIVE_INFINITY, high = 0;
        for (int i = 0; i < columns.length; i++) {
            int from = i * slots / columns.length, end = (i + 1) * slots / columns.length;
            long middle = Math.max(0, now.getEpochSecond() - (2 * start + from + end) * step / 2);
            details.add(new Column(Duration.ofSeconds(middle), median(all[0], from, end), median(all[1], from, end),
                    median(all[2], from, end), median(all[3], from, end)));
            double median = median(samples, from, end);
            if (median == 0) {
                columns[i] = Double.NaN;
                continue;
            }
            columns[i] = median;
            low = Math.min(low, median);
            high = Math.max(high, median);
        }
        return new Chart(first, last, low, high, count, count < slots, columns, details);
    }

    static BazaarGraphView build(Menu menu, String id, Prices prices, Options options, OrderBook own, Instant now,
                                 double tax) {
        var rows = new ArrayList<Element>();
        var tips = new IdentityHashMap<Element, ItemTip>();
        double buy = prices.bazaarBuy(id).orElse(0);
        double sell = prices.bazaarSell(id).orElse(0);
        BazaarBook book = prices.bazaarBook(id).orElse(null);
        Double spread = null;
        if (buy > 0) rows.add(Ui.row("Instant buy", Format.coins(buy)));
        if (sell > 0) rows.add(Ui.row("Instant sell", Format.coins(sell)));
        if (buy > 0 && sell > 0) {
            spread = percent(buy - sell, buy);
            rows.add(Ui.row("Spread", Format.coins(buy - sell) + " · " + Format.shortNumber(spread) + "%"));
            flip(rows, tips, buy, sell, prices.npcSell(id).orElse(0), tax, book);
        }
        var chart = chart(prices.bazaarHistory(id, options.span()), options.span(), options.buy, now);
        if (chart != null && options.history) chart.append(rows, options.window, options.volume, tips);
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
            if (max > 0 && (chart == null || !options.history)) rows.add(new Element.Spacer(CHART_WIDTH, 0));
            String name = menu.titleDetail().orElse(id);
            ladder(rows, bids.levels, true, max, own, id, name, now);
            ladder(rows, asks.levels, false, max, own, id, name, now);
            if (book != null && (buyDepth > 0 || sellDepth > 0)) {
                downloaded = true;
                rows.add(Ui.row("In orders", Format.shortNumber(buyDepth) + " buy · "
                        + Format.shortNumber(sellDepth) + " sell"));
            }
        }
        if (options.volume && book != null) {
            downloaded |= book.instantBuysWeek() > 0 || book.instantSellsWeek() > 0;
            if (book.instantBuysWeek() > 0) rows.add(Ui.row("Bought/week", Format.shortNumber(book.instantBuysWeek())));
            if (book.instantSellsWeek() > 0) rows.add(Ui.row("Sold/week", Format.shortNumber(book.instantSellsWeek())));
        }
        var initial = BazaarFreshness.at(fetched, prices.bazaarRefresh().orElse(null), now);
        return new BazaarGraphView(id, menu.titleDetail().orElse(id), List.copyOf(rows), downloaded, fetched,
                initial, chart == null ? null : chart.change(), spread, buyDepth, sellDepth, tips);
    }

    /** Traded at once fewer times a week than this, the spread is two lonely orders and nobody fills a flip. */
    static final long THIN = 500;

    /**
     * Buying by order and selling again, by sell offer after the tax or to an NPC, whichever leaves more. A buy
     * order is filled by those who sell at once and a sell offer by those who buy at once: where the book shows
     * hardly any of them, nothing is said.
     */
    private static void flip(List<Element> rows, Map<Element, ItemTip> tips, double buy, double sell, double npc,
                             double tax, BazaarBook book) {
        double offer = buy * (1 - tax);
        boolean toNpc = npc > offer;
        if (book != null && (book.instantSellsWeek() < THIN || !toNpc && book.instantBuysWeek() < THIN)) return;
        double gain = (toNpc ? npc : offer) - sell;
        Element row = Ui.row(toNpc ? "Flip to NPC" : "Flip after tax", (gain > 0 ? "+" : "") + Format.coins(gain) + " · "
                + Format.shortNumber(percent(gain, sell)) + "%", gain > 0 ? Tone.SUCCESS : Tone.WARNING);
        rows.add(row);
        tips.put(row, new ItemTip("", "§bPer item", List.of("Buy order §f" + Format.coins(sell),
                toNpc ? "NPC pays §f" + Format.coins(npc)
                        : "Sell offer §f" + Format.coins(buy) + "§7, " + Format.coins(offer) + " after tax")));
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
            cells.add(Ui.line(Format.shortNumber(level.amount()) + " in " + level.orders()));
            if (own.orders.stream().anyMatch(o -> o.buy == buy && !o.full && o.remaining() > 0
                    && o.expiresAt > now.toEpochMilli()
                    && (o.id.isBlank() ? o.product.equalsIgnoreCase(name) : o.id.equalsIgnoreCase(id))
                    && Math.abs(o.price - level.price()) <= 0.1 + Math.ulp(level.price())))
                cells.add(Ui.chip("You", Tone.ACCENT));
            rows.add(new Element.Flow(true, cells, 4, Align.CENTER));
        }
    }
}
