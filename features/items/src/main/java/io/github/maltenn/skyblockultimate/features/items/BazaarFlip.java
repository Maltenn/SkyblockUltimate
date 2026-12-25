package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RegisterFeature(id = "items.bazaar_flip")
public final class BazaarFlip implements Feature {
    private static final String ID = "items.bazaar_flip";
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", false);
    public static final Setting<Boolean> INSTANT_SALES = Setting.toggle(ID + ".instant_sales", true).more();
    public static final Setting<Boolean> INSTANT_BUYS = Setting.toggle(ID + ".instant_buys", false);
    public static final Setting<Boolean> CRAFTS = Setting.toggle(ID + ".crafts", true);
    public static final Setting<Boolean> SALE_LINE = Setting.toggle(ID + ".sale_line", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);
    public static final Setting<Boolean> RESET_SESSION = Setting.toggle(ID + ".reset_session", false);
    public static final Setting<Boolean> RESET_ALL = Setting.toggle(ID + ".reset_all", false);
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 3, 0, 8);
    public static final Setting<Long> STOCK_DAYS = Setting.wholeNumber(ID + ".stock_days", 3, 0, 30);

    public static final ValueKey<Long> INVESTED = ValueKey.of(ID + "_invested", Long.class);
    public static final ValueKey<Long> LOCKED = ValueKey.of(ID + "_locked", Long.class);
    public static final ValueKey<Long> STOCK = ValueKey.of(ID + "_stock", Long.class);
    public static final ValueKey<Long> EXPECTED = ValueKey.of(ID + "_expected", Long.class);
    public static final ValueKey<Long> STOCK_NOW = ValueKey.of(ID + "_stock_now", Long.class);
    public static final ValueKey<Long> PROFIT_SESSION = ValueKey.of(ID + "_profit_session", Long.class);
    public static final ValueKey<Long> PROFIT_TOTAL = ValueKey.of(ID + "_profit_total", Long.class);
    public static final ValueKey<Long> TAX_SESSION = ValueKey.of(ID + "_tax_session", Long.class);
    public static final ValueKey<Long> TAX_TOTAL = ValueKey.of(ID + "_tax_total", Long.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of(ID + "_per_hour", Long.class);
    public static final ValueKey<Long> SALES = ValueKey.of(ID + "_sales", Long.class);
    public static final ValueKey<Double> RETURN_PERCENT = ValueKey.of(ID + "_return_percent", Double.class);
    public static final ValueKey<Double> TAX_PERCENT = ValueKey.of(ID + "_tax_percent", Double.class);
    public static final ValueKey<String> BEST_ITEM = ValueKey.of(ID + "_best_item", String.class);
    static final ValueKey<FlipCard> CARD = ValueKey.of(ID + ".card", FlipCard.class);
    /** True for a while after a trade; the rest of the time the card waits for the details key. */
    static final ValueKey<Boolean> RECENT = ValueKey.of(ID + ".recent", Boolean.class);
    private static final long RECENT_MS = 600_000;

    private record Pending(TextMatch match, long at) {}
    private final List<Pending> pending = new ArrayList<>();
    private final List<Output<?>> outputs = new ArrayList<>();
    private Output<Long> invested, locked, stock, expected, stockNow, profitSession, profitTotal;
    private Output<Long> taxSession, taxTotal, perHour, sales;
    private Output<Double> returnPercent, taxPercent;
    private Output<String> bestItem;
    private Output<FlipCard> card;
    private Output<Boolean> recent;
    private FlipCard view;
    private InstantSource clock;
    private Settings settings;
    private Values values;
    private Triggers triggers;
    private Alerts alerts;
    private Tracker tracker;
    private Prices prices;
    private FlipCrafts crafts;
    private Scheduler scheduler;
    private Subscription timer;
    private FlipLedger ledger = new FlipLedger();
    /** The latest ledger of the profile: its per-item session rows are not in the saved text. */
    private static final class Kept { FlipLedger ledger; }
    private static final AcrossWarps<Kept> KEPT = new AcrossWarps<>(Kept::new);
    private String profile;
    private String saved;
    private boolean scanned;
    private boolean panelOpen;

    private static final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T previous;

        Output(ValuePublisher<T> publisher) { this.publisher = publisher; }

        void set(T value) {
            if (Objects.equals(previous, value)) return;
            previous = value;
            if (value == null) publisher.clear();
            else publisher.set(value);
        }
    }

    private <T> Output<T> output(FeatureContext context, ValueKey<T> key) {
        var out = new Output<>(context.own(values.publish(key)));
        outputs.add(out);
        return out;
    }

    @Override
    public void activate(FeatureContext context) {
        var owner = context.featureId();
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        tracker = context.service(Trackers.class).tracker(owner);
        context.own(tracker.onReset(() -> {
            if (profile == null) return;
            ledger.reset(false);
            refresh();
        }));
        prices = context.service(Prices.class);
        crafts = FlipCrafts.of(context.service(Recipes.class), prices);
        scheduler = context.scheduler();
        invested = output(context, INVESTED);
        locked = output(context, LOCKED);
        stock = output(context, STOCK);
        expected = output(context, EXPECTED);
        stockNow = output(context, STOCK_NOW);
        profitSession = output(context, PROFIT_SESSION);
        profitTotal = output(context, PROFIT_TOTAL);
        taxSession = output(context, TAX_SESSION);
        taxTotal = output(context, TAX_TOTAL);
        perHour = output(context, PER_HOUR);
        sales = output(context, SALES);
        returnPercent = output(context, RETURN_PERCENT);
        taxPercent = output(context, TAX_PERCENT);
        bestItem = output(context, BEST_ITEM);
        card = output(context, CARD);
        recent = output(context, RECENT);

        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Flips").hiddenByDefault()
                .placement(Placement.below(Id.of("items.bazaar_limit"), 4))
                .show(Show.WHEN_ACTIVE).happening(r -> r.get(RECENT).orElse(false))
                .content(r -> r.get(CARD).map(FlipCard::draw).orElse(Element.EMPTY))
                .preview(CARD, FlipCard.preview()).preview(RECENT, true).build()));
        context.own(context.service(MenuPanels.class).add(owner, contents ->
                settings.get(PANEL) && view != null && contents.menu().filter(BazaarFlip::bazaar).isPresent()
                        ? view.draw() : Element.EMPTY));
        var chat = context.service(ChatPatterns.class);
        for (var pattern : List.of(OrderPatterns.SETUP, OrderPatterns.BUY_CLAIM, OrderPatterns.SELL_CLAIM,
                OrderPatterns.BUY_CANCEL, OrderPatterns.SELL_CANCEL, OrderPatterns.FLIP, BazaarLimitPatterns.INSTANT)) {
            context.own(chat.on(owner, pattern, this::trade));
        }
        context.on(MenuChanged.class, e -> {
            if (e.menu().isEmpty() || !e.menu().map(Menu::title).equals(e.previous().map(Menu::title))) scanned = false;
            panelOpen = e.menu().filter(BazaarFlip::bazaar).isPresent();
            if (profile == null) return;
            if (panelOpen && !scanned) {
                FlipPatterns.tax(e.menu().orElseThrow()).ifPresent(rate -> {
                    ledger.readRate = rate;
                    scanned = true;
                });
            }
            if (panelOpen || timer != null || !ledger.lots.isEmpty()) refresh();
        });
        context.on(PricesUpdated.class, e -> {
            if (e.source() == PricesUpdated.Source.BAZAAR) refresh();
        });
        for (var setting : List.of(PANEL, ROWS, INSTANT_SALES, INSTANT_BUYS, STOCK_DAYS,
                SALE_LINE, SOUND, SellMethod.TAX_PERCENT)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        for (var reset : List.of(RESET_SESSION, RESET_ALL)) {
            context.own(settings.onChange(reset, on -> {
                if (!settings.get(reset)) return;
                settings.set(reset, false);
                if (profile == null) return;
                tracker.resetSession();
                if (reset == RESET_ALL) {
                    for (String counter : List.of("profit", "cost", "revenue", "tax", "sales",
                            "no_cost", "no_cost_coins", "kept")) tracker.replace(counter, 0);
                }
                ledger.reset(reset == RESET_ALL);
                refresh();
            }));
        }
        context.own(values.observe(BazaarWatch.COINS, ignored -> {
            // Watch may publish during a profile switch before our profile observer runs.
            if (Objects.equals(profile, values.get(SkyblockValues.PROFILE_ID).orElse(null))) refresh();
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
    }

    private static boolean bazaar(Menu menu) {
        return menu.type().startsWith("bazaar") || OrderPatterns.MENU_TITLE.test(menu.title())
                || BazaarMenus.view(menu).page() != BazaarMenus.Page.NONE;
    }

    private void identify(String id) {
        if (Objects.equals(profile, id)) return;
        profile = id;
        scanned = false;
        saved = id == null ? "" : tracker.label("ledger").orElse("");
        ledger = FlipCodec.decode(saved);
        if (id != null) {
            var kept = KEPT.of(values, id);
            // Only while the tracker still has the same session.
            if (kept.ledger != null && !tracker.sessionCounters().isEmpty()) ledger.resume(kept.ledger);
            kept.ledger = ledger;
            long now = clock.millis();
            for (var event : pending) {
                if (now - event.at <= 120000) book(event.match, event.at);
            }
            pending.clear();
        }
        refresh();
    }

    private void trade(TextMatch match) {
        long now = clock.millis();
        if (profile == null) {
            pending.removeIf(event -> now - event.at > 120000);
            if (pending.size() >= 64) pending.removeFirst();
            pending.add(new Pending(match, now));
            return;
        }
        book(match, now);
        refresh();
    }

    private double rate() {
        return ledger.rate(settings.get(SellMethod.TAX_PERCENT));
    }

    private void book(TextMatch match, long now) {
        tracker.add("kept", ledger.expire(now, settings.get(STOCK_DAYS)));
        ledger.crafts = settings.get(CRAFTS) ? crafts : FlipCrafts.NONE;
        var trade = ledger.apply(match, now, rate(), settings.get(INSTANT_BUYS), settings.get(INSTANT_SALES));
        tracker.setLabel("last_trade", Long.toString(now));
        if (trade instanceof FlipLedger.Purchase purchase) {
            var lot = purchase.lot();
            triggers.fire(Id.of(ID + "_bought"), Map.of("item", lot.item(), "amount", lot.amount(),
                    "cost", lot.cost(), "kind", purchase.kind()));
        } else if (trade instanceof FlipLedger.Sale sale) {
            if (sale.unmatched() > 0) {
                tracker.add("no_cost", 1);
                tracker.add("no_cost_coins", sale.unmatched());
            }
            var r = sale.result();
            if (r.sold() == 0) return;
            tracker.add("profit", r.profit());
            tracker.add("cost", r.cost());
            tracker.add("revenue", r.revenue());
            tracker.add("tax", r.tax());
            tracker.add("sales", 1);
            double percent = r.profit() / r.cost() * 100;
            triggers.fire(Id.of(ID + "_sold"), Map.of("item", r.item(), "amount", r.sold(),
                    "cost", r.cost(), "revenue", r.revenue(), "profit", r.profit(), "percent", percent,
                    "tax", r.tax(), "tax_known", sale.taxKnown(), "kind", sale.kind(), "exact", sale.exact()));
            if (settings.get(SALE_LINE)) {
                alerts.line("Flip · " + r.item() + " · " + FlipCard.signed(r.profit())
                        + " (" + Format.shortNumber(percent) + "%)", 3);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
            }
        }
    }

    private void refresh() {
        if (profile == null) {
            outputs.forEach(out -> out.set(null));
            view = null;
            schedule(false);
            return;
        }
        long now = clock.millis();
        tracker.add("kept", ledger.expire(now, settings.get(STOCK_DAYS)));
        String encoded = FlipCodec.encode(ledger);
        if (!encoded.equals(saved)) {
            tracker.setLabel("ledger", encoded);
            saved = encoded;
        }
        double rate = rate();
        double orders = values.get(BazaarWatch.COINS).map(Long::doubleValue).orElseGet(ledger::locked);
        double basis = ledger.stock();
        double forecast = ledger.expected(rate);
        var quote = ledger.quote(rate, item -> prices.idForName(item)
                .map(id -> prices.bazaarSell(id).orElse(0)).orElse(0.0));
        double profit = tracker.session("profit");
        double cost = tracker.session("cost");
        Double percent = cost == 0 ? null : Math.round(profit / cost * 1000) / 10.0;
        var ranked = ledger.session.values().stream()
                .sorted(Comparator.comparingDouble((FlipLedger.ItemResult r) -> -Math.abs(r.profit()))).toList();
        view = new FlipCard(orders, basis, profit, tracker.total("profit"), percent, forecast,
                tracker.session("tax"), rate, ledger.readRate > 0, tracker.perHour("profit"), quote,
                ranked.stream().limit(settings.get(ROWS)).toList(), tracker.session("kept"),
                Math.round(tracker.session("no_cost")), ledger.unsure, ledger.approximate, ledger.unknownTax);
        invested.set(Math.round(orders + basis));
        locked.set(Math.round(orders));
        stock.set(Math.round(basis));
        expected.set(Math.round(forecast));
        stockNow.set(quote.missing() > 0 && quote.basis() == 0 ? null : Math.round(quote.now()));
        profitSession.set(Math.round(profit));
        profitTotal.set(Math.round(view.total()));
        taxSession.set(ledger.unknownTax ? null : Math.round(view.tax()));
        taxTotal.set(ledger.unknownTotalTax ? null : Math.round(tracker.total("tax")));
        perHour.set(Math.round(view.hourly()));
        sales.set(Math.round(tracker.session("sales")));
        returnPercent.set(percent);
        taxPercent.set(rate * 100);
        bestItem.set(ranked.stream().max(Comparator.comparingDouble(FlipLedger.ItemResult::profit))
                .map(FlipLedger.ItemResult::item).orElse(null));
        boolean visible = orders + basis > 0
                || ledger.lastSale >= 0 && now - ledger.lastSale < 600000;
        card.set(visible ? view : null);
        recent.set(visible && now - lastTrade() < RECENT_MS ? true : null);
        schedule(visible || panelOpen && settings.get(PANEL));
    }

    private long lastTrade() {
        return tracker.label("last_trade").flatMap(SavedNumbers::whole).orElse(0L);
    }

    private void schedule(boolean active) {
        if (active && timer == null) timer = scheduler.every(1200, this::refresh);
        if (!active && timer != null) {
            timer.close();
            timer = null;
        }
    }
}
