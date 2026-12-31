package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.OrderBook.HOUR;
import static io.github.maltenn.skyblockultimate.features.items.OrderPatterns.number;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.SessionCard;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.BuyOrders;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.OrderBook.Tracked;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Passive, profile-scoped Bazaar monitor. No interaction with the order menu. */
@RegisterFeature(id = "items.bazaar_watch")
public final class BazaarWatch implements Feature {
    private static final String ID = "items.bazaar_watch";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 4, 1, 8).onlyIf(HUD);
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(ID + ".tooltip", true);
    public static final Setting<Boolean> ALERT_FILLED = Setting.toggle(ID + ".alert_filled", false);
    public static final Setting<Boolean> ALERT_OUTBID = Setting.toggle(ID + ".alert_outbid", true);
    public static final Setting<Long> OUTBID_COOLDOWN = Setting.wholeNumber(ID + ".outbid_cooldown", 10, 0, 240).onlyIf(ALERT_OUTBID);
    public static final Setting<Boolean> ALERT_STALE = Setting.toggle(ID + ".alert_stale", false);
    public static final Setting<Long> STALE_HOURS = Setting.wholeNumber(ID + ".stale_hours", 24, 1, 168);
    public static final Setting<Long> EXPIRE_WARN_HOURS = Setting.wholeNumber(ID + ".expire_warn_hours", 12, 0, 72);
    public static final Setting<Boolean> REMIND_ON_JOIN = Setting.toggle(ID + ".remind_on_join", true);
    public static final Setting<Boolean> HIDE_OWNER = Setting.toggle(ID + ".hide_owner", false).more();
    public static final Setting<Boolean> HIDE_PARTNERS = Setting.toggle(ID + ".hide_partners", false).more();
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);

    public static final ValueKey<Long> OPEN = ValueKey.of("items.bazaar_orders_open", Long.class);
    public static final ValueKey<Long> CLAIMABLE = ValueKey.of("items.bazaar_orders_claimable", Long.class);
    public static final ValueKey<Long> OUTBID = ValueKey.of("items.bazaar_orders_outbid", Long.class);
    public static final ValueKey<Long> STALE = ValueKey.of("items.bazaar_orders_stale", Long.class);
    public static final ValueKey<Long> COINS = ValueKey.of("items.bazaar_orders_coins", Long.class);
    public static final ValueKey<Long> OFFER_VALUE = ValueKey.of("items.bazaar_orders_offer_value", Long.class);
    public static final ValueKey<Long> READ_HOURS = ValueKey.of("items.bazaar_orders_read_hours", Long.class);
    static final ValueKey<BuyOrders> BUYING = ValueKey.of("items.bazaar_buy_orders", BuyOrders.class);
    private static final ValueKey<OrderCard> CARD = ValueKey.of(ID + ".card", OrderCard.class);
    private static final ValueKey<Boolean> SHOW = ValueKey.of(ID + ".happening", Boolean.class);

    private record Pending(TextMatch match, long at) {}

    /** @param held the words for the card after a fight, where nothing can be done about it before */
    private record News(String key, String held, String line, boolean asked) {}

    private static final List<String> KINDS = List.of("ready", "filled", "outbid", "stale", "expiry");

    private static String key(Tracked o) {
        return o.side() + " " + o.product + " " + o.amount;
    }

    private final List<Pending> pending = new ArrayList<>();
    /** Profiles already reminded since the game started. */
    private static final AcrossWarps<Set<String>> JOINED = new AcrossWarps<>(HashSet::new);
    private Set<String> joined;
    private SessionCard session;
    private Scheduler scheduler;
    private InstantSource clock;
    private Settings settings;
    private Tracker tracker;
    private Prices prices;
    private Alerts alerts;
    private Triggers triggers;
    private SkyblockState state;
    private ValuePublisher<Long> open, claimable, outbid, stale, coins, offers, read;
    private ValuePublisher<OrderCard> card;
    private ValuePublisher<BuyOrders> buying;
    private ValuePublisher<Boolean> happening;
    private OrderBook book = new OrderBook();
    private String profile, saved;
    private long recentUntil;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        state = context.service(SkyblockState.class);
        Values values = context.service(Values.class);
        joined = JOINED.of(values);
        session = SessionCard.of(context);
        scheduler = context.scheduler();
        open = context.own(values.publish(OPEN));
        claimable = context.own(values.publish(CLAIMABLE));
        outbid = context.own(values.publish(OUTBID));
        stale = context.own(values.publish(STALE));
        coins = context.own(values.publish(COINS));
        offers = context.own(values.publish(OFFER_VALUE));
        read = context.own(values.publish(READ_HOURS));
        card = context.own(values.publish(CARD));
        buying = context.own(values.publish(BUYING));
        happening = context.own(values.publish(SHOW));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Bazaar orders")
                .placement(Placement.below(Id.of("everyday.auctions"), 4))
                .show(Show.WHEN_ACTIVE).happening(r -> r.get(SHOW).orElse(false))
                .content(r -> r.get(CARD).map(OrderCard::draw).orElse(Element.EMPTY))
                .preview(CARD, OrderCard.preview()).build()));
        context.own(context.service(MenuPanels.class).add(context.featureId(), contents ->
                profile != null && settings.get(PANEL) && contents.menu().filter(BazaarWatch::orders).isPresent()
                        ? panel() : Element.EMPTY));
        context.own(context.service(Tooltips.class).add(context.featureId(), this::tooltip));
        var names = new OrderNames(settings, context.service(Party.class));
        context.own(context.service(Tooltips.class).hideMenuLore(context.featureId(), names::hidden));
        var chat = context.service(ChatPatterns.class);
        for (var pattern : OrderPatterns.CHAT) context.own(chat.on(context.featureId(), pattern, this::chat));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresentOrElse(this::identify, this::reset)));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.on(MenuChanged.class, e -> e.menu().filter(BazaarWatch::orders).ifPresent(this::sync));
        context.on(PricesUpdated.class, e -> {
            if (profile != null && e.source() == PricesUpdated.Source.BAZAAR) refresh();
        });
        context.own(settings.onChange(HUD, ignored -> publish()));
        context.own(settings.onChange(ROWS, ignored -> publish()));
        context.own(settings.onChange(STALE_HOURS, ignored -> checkTime()));
        context.own(settings.onChange(EXPIRE_WARN_HOURS, ignored -> checkTime()));
        context.own(settings.onChange(ALERT_STALE, ignored -> checkTime()));
        context.scheduler().every(1200, this::checkTime);
    }

    private void reset() {
        // Tracker handles follow the current profile. Every mutation was saved before it switched.
        profile = null;
        book = new OrderBook();
        recentUntil = 0;
        for (var value : List.of(open, claimable, outbid, stale, coins, offers, read)) value.clear();
        buying.clear();
        card.clear();
        buying.clear();
        happening.clear();
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        reset();
        profile = id;
        book = OrderCodec.decode(tracker.label("book").orElse(""));
        saved = OrderCodec.encode(book);
        long now = clock.millis();
        long ready = book.totals(now, settings.get(STALE_HOURS)).claimable();
        if (joined.add(id) && ready > 0 && settings.get(REMIND_ON_JOIN)) {
            String text = ready + (ready == 1 ? " Bazaar order" : " Bazaar orders") + " ready to claim";
            session.unlessCarried(scheduler, SessionCard.BAZAAR, () -> alert(List.of(new News("ready", text, text, false))));
        }
        for (Pending event : pending) {
            if (now - event.at() <= 120000) apply(event.match(), event.at());
        }
        pending.clear();
        publish();
    }

    private static boolean orders(Menu menu) {
        return OrderPatterns.MENU_TITLE.test(menu.title());
    }

    private void sync(Menu menu) {
        if (profile == null || menu.items().isEmpty()) return;
        var lines = menu.items().stream().filter(item -> item.slot() < menu.slots())
                .map(OrderLore::read).flatMap(Optional::stream).limit(OrderBook.LIMIT).toList();
        book.sync(lines, clock.millis()).forEach(this::filled);
        // The player is looking at them.
        for (String kind : KINDS) alerts.settled(kind);
        resolveIds();
        checkTime();
    }

    private void resolveIds() {
        for (Tracked order : book.orders) {
            if (order.id.isBlank()) order.id = prices.idForName(order.product).orElse("");
        }
    }

    private void chat(TextMatch match) {
        long now = clock.millis();
        if (profile == null) {
            if (pending.size() >= 64) pending.removeFirst();
            pending.add(new Pending(match, now));
            return;
        }
        var before = List.copyOf(book.orders);
        apply(match, now);
        for (Tracked o : before) {
            if (!book.orders.contains(o)) for (String kind : KINDS) alerts.settled(kind + "/" + key(o));
        }
        publish();
    }

    private void apply(TextMatch match, long now) {
        var pattern = match.pattern();
        if (pattern.equals(OrderPatterns.BUY_CANCEL)) {
            book.cancelledBuy(number(match.group("coins")));
            return;
        }
        String item = match.group("item");
        long amount = Math.round(number(match.group("amount")));
        if (amount <= 0) return;
        if (pattern.equals(OrderPatterns.SETUP) || pattern.equals(OrderPatterns.NOTICE)) {
            boolean buy = match.group("side").equalsIgnoreCase("Buy Order");
            if (pattern.equals(OrderPatterns.SETUP)) {
                book.setup(buy, item, amount, number(match.group("coins")), now).placed = true;
            } else {
                filled(book.filled(buy, item, amount, now));
            }
        } else if (pattern.equals(OrderPatterns.SELL_CANCEL)) {
            book.cancelledSell(item, amount);
        } else if (pattern.equals(OrderPatterns.FLIP)) {
            book.flipped(item, amount, now);
        } else {
            boolean buy = pattern.equals(OrderPatterns.BUY_CLAIM);
            double value = number(match.group("coins"));
            book.claimed(buy, item, amount, value, OrderPatterns.step(match.group("coins")),
                    number(match.group("price")), OrderPatterns.step(match.group("price")), now);
            triggers.fire(Id.of("items.bazaar_order_claimed"), Map.of("side", buy ? "buy" : "sell",
                    "item", item, "amount", amount, "coins", value));
        }
        resolveIds();
    }

    private void filled(Tracked o) {
        if (o.alertedFilled) return;
        o.alertedFilled = true;
        alerts.settled("outbid/" + key(o));
        triggers.fire(Id.of("items.bazaar_order_filled"), Map.of("side", o.side(), "item", o.product,
                "amount", o.amount, "price", Double.isFinite(o.price) ? o.price : "?"));
        if (settings.get(ALERT_FILLED)) {
            alert(List.of(new News("filled/" + key(o), o.product + " filled",
                    (o.buy ? "Buy order" : "Sell offer") + " filled · " + o.product + " ×" + o.amount, true)));
        }
    }

    private void refresh() {
        long now = clock.millis();
        resolveIds();
        var messages = new ArrayList<News>();
        for (Tracked o : book.checkPrices(prices::bazaarSell, prices::bazaarBuy, now)) {
            triggers.fire(Id.of("items.bazaar_order_outbid"), Map.of("side", o.side(), "item", o.product,
                    "price", o.price, "best", o.best));
            if (settings.get(ALERT_OUTBID) && (o.beatenAlertAt < 0
                    || now - o.beatenAlertAt >= settings.get(OUTBID_COOLDOWN) * 60000)) {
                o.beatenAlertAt = now;
                messages.add(new News("outbid/" + key(o), (o.buy ? "Outbid on " : "Undercut on ") + o.product,
                        (o.buy ? "Outbid" : "Undercut") + " · " + o.product + " · best price now " + Format.coins(o.best), false));
            }
        }
        for (Tracked o : book.orders) if (o.rank == OrderBook.Rank.TOP || o.rank == OrderBook.Rank.TIED) alerts.settled("outbid/" + key(o));
        alert(messages);
        publish();
    }

    private void checkTime() {
        long now = clock.millis();
        pending.removeIf(event -> now - event.at() > 120000);
        if (profile == null) return;
        var messages = new ArrayList<News>();
        for (Tracked o : book.orders) {
            if (!o.alertedStale && o.stale(now, settings.get(STALE_HOURS))) {
                o.alertedStale = true;
                long hours = (now - o.progressAt) / HOUR;
                triggers.fire(Id.of("items.bazaar_order_stale"), Map.of("side", o.side(), "item", o.product,
                        "hours", hours));
                if (settings.get(ALERT_STALE)) messages.add(new News("stale/" + key(o),
                        "No progress on " + o.product, "No progress for " + hours + "h · " + o.product, true));
            }
            if (!o.alertedExpiry && o.expiring(now, settings.get(EXPIRE_WARN_HOURS))) {
                o.alertedExpiry = true;
                long left = Math.max(0, o.expiresAt - now);
                triggers.fire(Id.of("items.bazaar_order_expiring"), Map.of("side", o.side(), "item", o.product,
                        "hours_left", left / HOUR));
                String order = o.product + (o.buy ? " buy order" : " sell offer");
                messages.add(new News("expiry/" + key(o), order + (left == 0 ? " expired" : " expires soon"),
                        order + (left == 0 ? o.estimated ? " probably expired" : " expired"
                        : (o.estimated ? " expires in about " : " expires in ") + OrderCard.age(left)), false));
            }
        }
        alert(messages);
        publish();
    }

    /** There is one line above the action bar: several orders at once share it. */
    private void alert(List<News> messages) {
        if (messages.isEmpty()) return;
        recentUntil = clock.millis() + 60000;
        var now = messages.stream().filter(n -> !alerts.hold(n.key(), n.held(), settings.get(SOUND))).toList();
        if (now.isEmpty()) return;
        String text = now.getFirst().line() + (now.size() > 1 ? " · +" + (now.size() - 1) + " more" : "");
        if (now.stream().anyMatch(News::asked)) alerts.asked(text, 3);
        else alerts.line(text, 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private void publish() {
        if (profile == null) return;
        String text = OrderCodec.encode(book);
        if (!text.equals(saved)) {
            tracker.setLabel("book", text);
            saved = text;
        }
        long now = clock.millis();
        long hours = settings.get(STALE_HOURS);
        var totals = book.totals(now, hours);
        open.set(totals.open());
        claimable.set(totals.claimable());
        outbid.set(totals.beaten());
        stale.set(totals.stale());
        coins.set(totals.coins());
        offers.set(totals.offers());
        if (book.unsure) buying.clear();
        else buying.set(new BuyOrders(book.buying(now)));
        if (book.lastSync < 0) read.clear();
        else read.set(Math.max(0, now - book.lastSync) / HOUR);
        boolean visible = settings.get(HUD);
        happening.set(visible && (totals.claimable() > 0 || now < recentUntil));
        if (visible) card.set(OrderCard.snapshot(book, totals, now, hours, settings.get(EXPIRE_WARN_HOURS),
                settings.get(ROWS)));
        else card.clear();
    }

    private Element panel() {
        long now = clock.millis();
        return OrderCard.panel(book, book.totals(now, settings.get(STALE_HOURS)), now);
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (profile == null || !settings.get(TOOLTIP) || state.menu().filter(BazaarWatch::orders).isEmpty()) {
            return List.of();
        }
        return OrderLore.read(item).flatMap(line -> book.orders.stream().filter(o -> o.matches(line)
                        && o.filled == line.filled() && o.owner.equals(line.owner().orElse(""))).findFirst())
                .map(o -> {
                    long now = clock.millis();
                    String progress = o.filled == 0 ? "no fills yet" : "last fill " + OrderCard.ago(now - o.progressAt);
                    return List.of(new TooltipLine("Placed " + OrderCard.ago(now - o.placedAt) + " · " + progress,
                            TooltipLine.GRAY));
                }).orElse(List.of());
    }
}
