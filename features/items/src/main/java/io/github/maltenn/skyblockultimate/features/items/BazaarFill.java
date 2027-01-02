package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.DepthBook.Depth;
import io.github.maltenn.skyblockultimate.features.items.FillModel.Estimate;
import io.github.maltenn.skyblockultimate.features.items.FillModel.Status;
import io.github.maltenn.skyblockultimate.features.items.OrderBook.Tracked;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

@RegisterFeature(id = "items.bazaar_fill")
public final class BazaarFill implements Feature {
    private static final String ID = "items.bazaar_fill";
    private static final Id WATCH = Id.of("items.bazaar_watch");
    private static final Setting<Boolean> ORDERS = Setting.toggle("items.bazaar_watch.enabled", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 4, 1, 8);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(ID + ".tooltip", true);
    public static final Setting<Boolean> ALERT_LIKELY_FILLED = Setting.toggle(ID + ".alert_likely_filled", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);
    public static final Setting<Long> FRESH_SECONDS = Setting.wholeNumber(ID + ".fresh_seconds", 60, 10, 600);
    public static final Setting<Long> RATE_LOW_PERCENT = Setting.wholeNumber(ID + ".rate_low_percent", 50, 10, 100);
    public static final Setting<Long> RATE_HIGH_PERCENT = Setting.wholeNumber(ID + ".rate_high_percent", 150, 100, 500);
    public static final Setting<Long> DEPTH_MAX_HOURS = Setting.wholeNumber(ID + ".depth_max_hours", 6, 1, 48);

    public static final ValueKey<Long> ESTIMATED = ValueKey.of(ID + "_estimated", Long.class);
    public static final ValueKey<Long> LIKELY_FILLED = ValueKey.of(ID + "_likely_filled", Long.class);
    public static final ValueKey<Long> FILLING = ValueKey.of(ID + "_filling", Long.class);
    public static final ValueKey<Long> QUEUED = ValueKey.of(ID + "_queued", Long.class);
    public static final ValueKey<Long> PRICE_AGE_MINUTES = ValueKey.of(ID + "_price_age_minutes", Long.class);
    public static final ValueKey<Long> NEXT_ETA_MINUTES = ValueKey.of(ID + "_next_eta_minutes", Long.class);
    /** Items at better prices than the first queued order in the list. */
    public static final ValueKey<Long> AHEAD = ValueKey.of(ID + "_ahead", Long.class);
    public static final ValueKey<String> TEXT = ValueKey.of(ID + "_text", String.class);
    private static final ValueKey<FillCard> CARD = ValueKey.of(ID + ".card", FillCard.class);

    private InstantSource clock;
    private Prices prices;
    private Settings settings;
    private SkyblockState sky;
    private Tracker watch, own;
    private Alerts alerts;
    /** Keys of the open orders at the last reading. */
    private final HashSet<String> open = new HashSet<>();
    private Triggers triggers;
    private ValuePublisher<Long> estimated, likely, filling, queued, priceAge, eta, ahead;
    private ValuePublisher<String> text;
    private ValuePublisher<FillCard> card;
    private FillCard shown;
    private String profile, saved;
    private FillCodec.State state;
    private OrderBook book;
    private boolean pending, pendingRefresh;
    private long bestAt, recentUntil;
    private List<TooltipLine> buyTips = List.of(), sellTips = List.of();
    /** Open orders for the product on screen, and the lines made for the last hovered button. */
    private List<Tracked> mine = List.of();
    private MenuItem lined;
    private List<MenuLine> lines = List.of();

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        bestAt = prices.bazaarUpdated().map(Instant::toEpochMilli).orElse(0L);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        sky = context.service(SkyblockState.class);
        var trackers = context.service(Trackers.class);
        watch = trackers.tracker(WATCH);
        own = trackers.tracker(context.featureId());
        Values values = context.service(Values.class);
        estimated = context.own(values.publish(ESTIMATED));
        likely = context.own(values.publish(LIKELY_FILLED));
        filling = context.own(values.publish(FILLING));
        queued = context.own(values.publish(QUEUED));
        priceAge = context.own(values.publish(PRICE_AGE_MINUTES));
        eta = context.own(values.publish(NEXT_ETA_MINUTES));
        ahead = context.own(values.publish(AHEAD));
        text = context.own(values.publish(TEXT));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Bazaar fill estimate")
                .placement(Placement.below(WATCH, 4)).show(Show.WHEN_ACTIVE)
                .happening(r -> r.get(CARD).map(FillCard::active).orElse(false))
                .content(BazaarFill::content).preview(CARD, FillCard.preview()).build()));
        // The two buttons are maps without a SkyBlock id, so only the menu's own tooltips reach them.
        context.own(context.service(Tooltips.class).addMenu(context.featureId(), this::tooltip));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> load(id.orElse(null))));
        load(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        context.own(settings.onChange(ORDERS, ignored -> load(profile)));
        for (var setting : List.of(ROWS, TOOLTIP, ALERT_LIKELY_FILLED, SOUND, FRESH_SECONDS,
                RATE_LOW_PERCENT, RATE_HIGH_PERCENT, DEPTH_MAX_HOURS))
            context.own(settings.onChange(setting, ignored -> compute(false)));
        var chat = context.service(ChatPatterns.class);
        for (var pattern : OrderPatterns.CHAT)
            context.own(chat.on(context.featureId(), pattern, ignored -> schedule(context)));
        context.on(MenuChanged.class, event -> event.menu().ifPresent(menu -> {
            if (OrderPatterns.MENU_TITLE.test(menu.title())) schedule(context);
            else if (enabled() && menu.type().equals("bazaar_item")) snapshot(menu);
        }));
        context.on(PricesUpdated.class, event -> {
            if (event.source() != PricesUpdated.Source.BAZAAR) return;
            bestAt = prices.bazaarUpdated().map(Instant::toEpochMilli).orElseGet(clock::millis);
            if (pending) pendingRefresh = true;
            else compute(true);
        });
        context.scheduler().every(1200, () -> {
            if (!pending) compute(false);
        });
    }

    static Element content(ValueReader values) {
        return values.get(CARD).map(FillCard::draw).orElse(Element.EMPTY);
    }

    private boolean enabled() { return profile != null && settings.get(ORDERS); }

    private void load(String id) {
        // Handles already point at the new profile. Every previous change was saved immediately.
        profile = id;
        recentUntil = 0;
        book = new OrderBook();
        buyTips = sellTips = List.of();
        mine = List.of();
        lined = null;
        for (var publisher : List.of(estimated, likely, filling, queued, priceAge, eta, ahead, text, card)) publisher.clear();
        shown = null;
        saved = id == null ? "" : own.label("fill").orElse("");
        state = FillCodec.decode(saved);
        if (id != null) reread(false);
    }

    private void schedule(FeatureContext context) {
        if (pending || !settings.get(ORDERS)) return;
        pending = true;
        context.scheduler().after(2, () -> {
            pending = false;
            if (enabled()) reread(pendingRefresh);
            pendingRefresh = false;
        });
    }

    private void reread(boolean refresh) {
        if (enabled()) {
            book = OrderCodec.decode(watch.label("book").orElse(""));
            book.orders.removeIf(o -> o.full);
            var keys = new HashSet<String>();
            for (var order : book.orders) {
                resolve(order);
                keys.add(FillHistory.key(order));
            }
            state.history().forget(keys);
            keys.forEach(open::remove);
            open.forEach(gone -> alerts.settled("fill/" + gone));
            open.clear();
            open.addAll(keys);
            for (var order : book.orders)
                state.history().entry(FillHistory.key(order)).read(order.filled, order.seenAt);
        }
        compute(refresh);
    }

    private void resolve(Tracked order) {
        if (order.id.isBlank()) order.id = prices.idForName(order.product).orElse("");
        state.history().resolved(order);
    }

    private void snapshot(Menu menu) {
        BazaarMenus.productId(menu, prices).ifPresent(id -> {
            long now = clock.millis();
            TopOrdersReader.read(menu, id, true, now).ifPresent(state.depth()::put);
            TopOrdersReader.read(menu, id, false, now).ifPresent(state.depth()::put);
        });
        compute(false);
    }

    private record Result(Tracked order, Estimate estimate, Optional<Depth> depth, FillHistory.Entry entry) {
        Status status() { return estimate.status(); }
        int priority() { return status() == Status.READ ? Integer.MAX_VALUE : status().ordinal(); }
    }

    private Result evaluate(Tracked o, FillModel.Tuning tuning, long now, boolean refresh) {
        resolve(o);
        String key = FillHistory.key(o);
        var entry = state.history().entry(key);
        if (o.id.isBlank()) return new Result(o, new Estimate(Status.UNKNOWN, o.filled), Optional.empty(), entry);
        var best = o.buy ? prices.bazaarSell(o.id) : prices.bazaarBuy(o.id);
        if ((refresh || entry.tiedSince == 0) && bestAt > Math.max(o.placedAt, o.seenAt)
                && bestAt <= now && best.orElse(0) > 0)
            entry.top(Math.abs(best.getAsDouble() - o.price) <= 1e-9, bestAt);
        // Whichever is newer: the levels last shown on the product page or the whole public book.
        var market = prices.bazaarBook(o.id);
        var book = market.flatMap(b -> DepthBook.of(o.id, o.buy, b)).filter(d -> usable(d, o, tuning, now));
        var page = state.depth().get(o.id, o.buy).filter(d -> usable(d, o, tuning, now));
        boolean live = book.isPresent() && page.filter(p -> p.at() >= book.get().at()).isEmpty();
        var depth = live ? book : page;
        long week = market.map(b -> o.buy ? b.instantSellsWeek() : b.instantBuysWeek()).orElse(0L);
        var input = new FillModel.Input(o.buy, o.price, o.amount, o.filled, o.seenAt, best, bestAt,
                o.placedAt, depth, live, state.history().ratePerHour(key),
                week > 0 ? OptionalDouble.of(week / 168.0) : OptionalDouble.empty(), entry.tiedSince, tuning);
        return new Result(o, FillModel.estimate(input, now), depth, entry);
    }

    private static boolean usable(Depth d, Tracked o, FillModel.Tuning tuning, long now) {
        return d.at() > o.placedAt && d.at() <= now && now - d.at() <= tuning.depthMaxMillis();
    }

    private void compute(boolean refresh) {
        if (profile == null) return;
        if (!enabled()) {
            display(new FillCard(List.of(), "", Tone.NEUTRAL, "Turn on Bazaar order alerts", false));
            return;
        }
        long now = clock.millis();
        var tuning = new FillModel.Tuning(settings.get(FRESH_SECONDS) * 1000, settings.get(RATE_LOW_PERCENT) / 100.0,
                settings.get(RATE_HIGH_PERCENT) / 100.0, settings.get(DEPTH_MAX_HOURS) * OrderBook.HOUR);
        var results = book.orders.stream().map(o -> evaluate(o, tuning, now, refresh))
                .sorted(Comparator.comparingInt(Result::priority).thenComparingLong(r -> r.order.placedAt)).toList();
        var rows = results.stream().limit(settings.get(ROWS)).map(r -> FillCard.row(r.order, r.estimate, r.depth, now)).toList();
        results.stream().filter(r -> r.status() == Status.QUEUED && r.depth.isPresent()).findFirst()
                .ifPresentOrElse(r -> ahead.set(r.estimate.aheadLow()), ahead::clear);
        if (rows.isEmpty()) text.clear();
        else text.set(rows.getFirst().text());
        estimated.set(results.stream().filter(r -> r.status() != Status.UNKNOWN).count());
        long probable = results.stream().filter(r -> r.status() == Status.LIKELY_FILLED).count();
        long tied = results.stream().filter(r -> r.status() == Status.FILLING).count();
        likely.set(probable);
        filling.set(tied);
        queued.set(results.stream().filter(r -> r.status() == Status.QUEUED).count());
        results.stream().mapToLong(r -> r.estimate.etaLowMillis()).filter(t -> t >= 0).min()
                .ifPresentOrElse(t -> eta.set(t / 60000), eta::clear);
        long age = Math.max(0, now - bestAt);
        if (bestAt > 0) priceAge.set(age / 60000);
        else priceAge.clear();
        String chip = bestAt > 0 ? age < 60000 ? "Prices just read" : "Prices " + OrderCard.age(age) + " old" : "No prices yet";
        long oldest = book.orders.stream().mapToLong(o -> o.seenAt).min().orElse(book.lastSync);
        String hint = oldest <= 0 ? "Not read yet · open Manage Orders"
                : "Read " + OrderCard.ago(now - oldest) + (now - oldest > OrderBook.HOUR ? " · open Manage Orders" : "");
        prepareTips(results, chip, now);
        for (Result result : results) edge(result, now);
        display(new FillCard(rows, chip, bestAt > 0 && age > 900000 ? Tone.WARNING : Tone.NEUTRAL,
                hint, probable + tied > 0 || now < recentUntil));
        String encoded = FillCodec.encode(state);
        if (!encoded.equals(saved)) {
            own.setLabel("fill", encoded);
            saved = encoded;
        }
    }

    private void display(FillCard next) {
        if (!next.equals(shown)) {
            shown = next;
            card.set(next);
        }
    }

    private void edge(Result result, long now) {
        var entry = result.entry;
        Status from = entry.status;
        Status to = result.status();
        if (from == to) return;
        // A cold start has no price yet. Keep the previous market edge until prices arrive.
        if (bestAt == 0 && to == Status.UNKNOWN && from != Status.READ) return;
        entry.status = to;
        Tracked o = result.order;
        if (from == Status.LIKELY_FILLED) alerts.settled("fill/" + FillHistory.key(o));
        if (from != Status.READ && to != Status.READ)
            triggers.fire(Id.of(ID + "_status"), Map.of("side", o.side(), "item", o.product, "from", from.name(),
                    "to", to.name(), "low", result.estimate.low(), "high", result.estimate.high()));
        if (to != Status.LIKELY_FILLED) return;
        triggers.fire(LIKELY_FILLED.id(), Map.of("side", o.side(), "item", o.product, "amount", o.amount, "price", o.price));
        if (!entry.alerted && settings.get(ALERT_LIKELY_FILLED)) {
            entry.alerted = true;
            recentUntil = now + 60000;
            if (alerts.hold("fill/" + FillHistory.key(o), "Probably filled: " + o.product, settings.get(SOUND))) return;
            alerts.asked("Probably filled · " + o.product, 3);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        }
    }

    private void prepareTips(List<Result> results, String chip, long now) {
        buyTips = sellTips = List.of();
        mine = List.of();
        lined = null;
        if (!settings.get(TOOLTIP)) return;
        var id = sky.menu().filter(menu -> menu.type().equals("bazaar_item"))
                .flatMap(menu -> BazaarMenus.productId(menu, prices));
        if (id.isEmpty()) return;
        mine = results.stream().map(Result::order).filter(o -> id.get().equals(o.id)).toList();
        var buys = new ArrayList<TooltipLine>();
        var sells = new ArrayList<TooltipLine>();
        for (Result result : results) {
            var o = result.order;
            if (!id.get().equals(o.id) || result.depth.isEmpty() || !Double.isFinite(o.price)) continue;
            String ahead = FillCard.ahead(result.depth.get(), o);
            String read = o.seenAt == 0 ? "not read yet" : "read " + OrderCard.ago(now - o.seenAt);
            String line = "Your ×" + o.amount + " at " + Format.coins(o.price) + ": ~" + ahead + " ahead · "
                    + (result.status() == Status.UNKNOWN ? "fill unknown"
                            : FillCard.range(result.estimate, o.amount, true) + " filled") + " · " + chip.toLowerCase(Locale.ROOT) + " · " + read;
            (o.buy ? buys : sells).add(new TooltipLine(line, TooltipLine.GRAY));
        }
        buyTips = List.copyOf(buys);
        sellTips = List.copyOf(sells);
    }

    private List<MenuLine> tooltip(Menu menu, MenuItem item) {
        if (mine.isEmpty() || !menu.type().equals("bazaar_item") || item.slot() >= menu.slots()) return List.of();
        if (item.equals(lined)) return lines;
        lined = item;
        boolean buy = ItemPatterns.CREATE_BUY.compiled().matcher(item.name()).matches();
        lines = buy || ItemPatterns.CREATE_SELL.compiled().matcher(item.name()).matches()
                ? marks(item.lore(), mine.stream().filter(o -> o.buy == buy).toList(), buy ? buyTips : sellTips) : List.of();
        return lines;
    }

    /** Under each listed price, what you have there. The summary follows the last price, or the button's own words. */
    static List<MenuLine> marks(List<String> lore, List<Tracked> orders, List<TooltipLine> summary) {
        if (orders.isEmpty()) return List.of();
        var marks = new ArrayList<MenuLine>();
        int last = -1;
        for (int i = 0; i < lore.size(); i++) {
            var level = FillPatterns.TOP.compiled().matcher(lore.get(i).strip());
            if (!level.matches()) continue;
            last = i;
            long price = Math.round(OrderPatterns.number(level.group("price")) * 10);
            var here = orders.stream().filter(o -> Math.round(o.price * 10) == price).toList();
            if (here.isEmpty()) continue;
            long left = here.stream().mapToLong(Tracked::remaining).reduce(0, DepthBook::sum);
            marks.add(new MenuLine(i, new TooltipLine("  Yours: " + String.format(Locale.ROOT, "%,d", left) + "x"
                    + (here.size() > 1 ? " in " + here.size() + " orders" : ""), TooltipLine.GREEN)));
        }
        for (var line : summary.subList(0, Math.min(3, summary.size()))) {
            marks.add(new MenuLine(last < 0 ? lore.size() - 1 : last, line));
        }
        return List.copyOf(marks);
    }
}
