package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.DarkAuctionBook.History;
import io.github.maltenn.skyblockultimate.features.items.DarkAuctionBook.Result;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@RegisterFeature(id = "items.dark_auction", islands = {"dark_auction"})
public final class DarkAuction implements Feature {
    private static final String ID = "items.dark_auction";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> CHAT_ITEM = Setting.toggle(ID + ".chat_item", true);
    public static final Setting<Boolean> SHOW_USUAL = Setting.toggle(ID + ".usual", true);
    public static final Setting<Boolean> SHOW_VALUE = Setting.toggle(ID + ".value", true);
    public static final Setting<Boolean> WIN_LINE = Setting.toggle(ID + ".win_line", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false).onlyIf(WIN_LINE);
    public static final Setting<Boolean> RESET_HISTORY = Setting.toggle(ID + ".reset_history", false);

    public static final ValueKey<String> ITEM = ValueKey.of(ID + "_item", String.class);
    public static final ValueKey<Long> START = ValueKey.of(ID + "_start", Long.class);
    public static final ValueKey<Long> USUAL = ValueKey.of(ID + "_usual", Long.class);
    public static final ValueKey<Long> VALUE = ValueKey.of(ID + "_value", Long.class);
    public static final ValueKey<String> LAST_ITEM = ValueKey.of(ID + "_last_item", String.class);
    public static final ValueKey<Long> LAST_BID = ValueKey.of(ID + "_last_bid", Long.class);
    public static final ValueKey<Long> SOLD = ValueKey.of(ID + "_sold", Long.class);
    public static final ValueKey<Long> SPENT_TOTAL = ValueKey.of(ID + "_spent_total", Long.class);
    public static final ValueKey<Long> WINS_TOTAL = ValueKey.of(ID + "_wins_total", Long.class);
    static final ValueKey<DarkAuctionCard> CARD = ValueKey.of(ID + ".card", DarkAuctionCard.class);

    private DarkAuctionBook book = new DarkAuctionBook();
    private History history = new History();
    private final List<Result> pending = new ArrayList<>();
    private String profile;
    private InstantSource clock;
    private Settings settings;
    private Tracker tracker;
    private Values values;
    private Prices prices;
    private Alerts alerts;
    private Triggers triggers;
    private Scheduler scheduler;
    private Subscription expiry;
    private ValuePublisher<String> item;
    private ValuePublisher<Long> start;
    private ValuePublisher<Long> usual;
    private ValuePublisher<Long> value;
    private ValuePublisher<String> lastItem;
    private ValuePublisher<Long> lastBid;
    private ValuePublisher<Long> sold;
    private ValuePublisher<Long> spentTotal;
    private ValuePublisher<Long> winsTotal;
    private ValuePublisher<DarkAuctionCard> card;

    @Override
    public void activate(FeatureContext context) {
        var owner = context.featureId();
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(owner);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        scheduler = context.scheduler();
        item = context.own(values.publish(ITEM));
        start = context.own(values.publish(START));
        usual = context.own(values.publish(USUAL));
        value = context.own(values.publish(VALUE));
        lastItem = context.own(values.publish(LAST_ITEM));
        lastBid = context.own(values.publish(LAST_BID));
        sold = context.own(values.publish(SOLD));
        spentTotal = context.own(values.publish(SPENT_TOTAL));
        winsTotal = context.own(values.publish(WINS_TOTAL));
        card = context.own(values.publish(CARD));

        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Dark Auction")
                .placement(Placement.screen(Anchor.TOP_LEFT, 8, 8)).takesTurns("everyday.event_timers", 20)
                .show(Show.WHEN_ACTIVE).activity(CARD).happening(r -> r.get(CARD).isPresent())
                .content(r -> r.get(CARD).map(c -> c.draw(r.get(HudWidget.EXPANDED).orElse(false))).orElse(Element.EMPTY))
                .preview(CARD, DarkAuctionCard.preview()).preview(HudWidget.EXPANDED, true).build()));

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(owner, DarkAuctionPatterns.LOT, match -> {
            String name = match.group("item").strip();
            var shown = book.current();
            book.announce("First".equals(match.group("order")), name, DarkAuctionItems.key(name, prices),
                    match.number("coins"), purse());
            // The sidebar may have opened this lot already. Only the starting bid is new then.
            if (shown != null && shown.start() == null && shown.item().equals(name)) refresh();
            else opened();
        }));
        context.own(chat.on(owner, DarkAuctionPatterns.SOLD, match -> close(match.number("coins"))));
        context.own(chat.on(owner, DarkAuctionPatterns.UNSOLD, match -> close(0)));
        context.own(context.service(ChatFilter.class).add(owner, this::decorate));
        context.on(SidebarChanged.class, e -> sidebar(e.sidebar().lines()));
        context.on(ItemGained.class, e -> won(book.gained(e.name(), e.priceKey(), clock.millis())));
        context.on(PurseChanged.class, e -> won(book.purse(e.current(), clock.millis())));
        context.on(PricesUpdated.class, e -> { if (book.current() != null) refresh(); });
        for (var setting : List.of(HUD, SHOW_USUAL, SHOW_VALUE)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(settings.onChange(RESET_HISTORY, ignored -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        sidebar(context.service(SkyblockState.class).sidebar().lines());
    }

    private void reset() {
        if (!settings.get(RESET_HISTORY) || profile == null) return;
        settings.set(RESET_HISTORY, false);
        tracker.removeLabel("history");
        tracker.resetSession();
        tracker.replace("wins", 0);
        tracker.replace("spent", 0);
        history = new History();
        refresh();
    }

    private void identify(String id) {
        if (Objects.equals(profile, id)) return;
        if (profile != null) {
            book = new DarkAuctionBook();
            pending.clear();
        }
        profile = id;
        history = id == null ? new History() : DarkAuctionCodec.decode(tracker.label("history").orElse(""));
        if (id != null) {
            reset();
            pending.removeIf(result -> clock.millis() - result.at() > 120_000);
            for (Result result : pending) {
                history.record(result);
                if (result.mine()) count(result);
            }
            if (!pending.isEmpty()) save();
            pending.clear();
        }
        refresh();
    }

    private Long purse() { return values.get(SkyblockValues.PURSE).orElse(null); }

    private void sidebar(List<String> lines) {
        if (book.current() != null) return;
        String name = DarkAuctionPatterns.sidebar(lines);
        if (book.sidebar(name, name == null ? null : DarkAuctionItems.key(name, prices), purse())) opened();
    }

    private void opened() {
        var lot = book.current();
        refresh();
        triggers.fire(Id.of(ID + "_lot"), lot.start() == null ? Map.of("item", lot.item())
                : Map.of("item", lot.item(), "start", lot.start()));
    }

    private ChatFilter.Decision decorate(String line) {
        String name = book.chatItem();
        if (name == null || !settings.get(CHAT_ITEM) || !DarkAuctionPatterns.result(line)) return ChatFilter.Decision.KEEP;
        return ChatFilter.Decision.insert(List.of(new ChatFilter.Insert(line.length(),
                List.of(new ChatFilter.Span(" (" + name + ")", 0xAAAAAA, false)), Optional.empty())));
    }

    private void close(long bid) {
        long now = clock.millis();
        Result result = book.close(bid, now);
        if (result == null) return;
        var fields = new HashMap<String, Object>();
        fields.put("item", result.display());
        fields.put("sold", bid > 0);
        if (bid > 0) fields.put("bid", bid);
        Long prior = history.usual(result.item());
        if (prior != null) fields.put("usual", prior);
        if (result.item() != null) {
            if (profile == null) {
                pending.removeIf(r -> now - r.at() > 120_000);
                if (pending.size() >= 64) pending.removeFirst();
                pending.add(result);
            } else {
                history.record(result);
                save();
            }
        }
        refresh();
        triggers.fire(Id.of(ID + "_result"), fields);
        Long balance = purse();
        if (bid > 0 && balance != null) won(book.purse(balance, now));
    }

    private void save() { tracker.setLabel("history", DarkAuctionCodec.encode(history)); }

    private void count(Result result) {
        tracker.add("wins", 1);
        tracker.add("spent", result.bid());
    }

    private void won(Result result) {
        if (result == null) return;
        if (profile == null) {
            int index = pending.lastIndexOf(new Result(result.item(), result.bid(), result.at(), false));
            if (index >= 0) pending.set(index, result);
        } else count(result);
        refresh();
        triggers.fire(Id.of(ID + "_won"), Map.of("item", result.item(), "bid", result.bid()));
        if (settings.get(WIN_LINE)) {
            alerts.asked("Won " + result.item() + " · " + DarkAuctionCard.coins(result.bid()), 3);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        }
    }

    private static <T> void update(ValuePublisher<T> output, T next) {
        if (next == null) output.clear();
        else output.set(next);
    }

    private void refresh() {
        var lot = book.current();
        Result last = book.last();
        var results = book.results();
        String name = lot == null ? null : lot.item();
        Long opening = lot == null ? null : lot.start();
        Long median = history.usual(name);
        Long market = lot == null ? null : DarkAuctionItems.value(name, DarkAuctionItems.key(name, prices), prices);
        update(item, name);
        update(start, opening);
        update(usual, median);
        update(value, market);
        update(lastItem, last == null ? null : last.item());
        update(lastBid, last == null || last.bid() == 0 ? null : last.bid());
        update(sold, lot == null && last == null ? null : results.stream().filter(r -> r.bid() > 0).count());
        update(spentTotal, profile == null ? null : Math.round(tracker.total("spent")));
        update(winsTotal, profile == null ? null : Math.round(tracker.total("wins")));

        if (expiry != null) {
            expiry.close();
            expiry = null;
        }
        long remaining = last == null ? 0 : last.at() + 180_000 - clock.millis();
        if (!settings.get(HUD) || lot == null && remaining <= 0) {
            card.clear();
            return;
        }
        card.set(new DarkAuctionCard(name, opening, settings.get(SHOW_USUAL) ? median : null,
                settings.get(SHOW_VALUE) ? market : null, results));
        if (lot == null) expiry = scheduler.after((int) ((remaining + 49) / 50), this::refresh);
    }
}
