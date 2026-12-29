package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.features.everyday.FireSaleRead.Stock;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "everyday.fire_sale")
public final class FireSale implements Feature {
    private static final AcrossWarps<FireSaleBook> BOOKS = new AcrossWarps<>(FireSaleBook::new);
    private static final String PREFIX = "everyday.fire_sale.";
    static final Setting<Boolean> ENABLED = Setting.toggle(PREFIX + "enabled", true);
    public static final Setting<String> WATCH = Setting.text(PREFIX + "watch", "");
    public static final Setting<Long> LOW_PERCENT = Setting.wholeNumber(PREFIX + "low_percent", 10, 0, 50);
    public static final Setting<Boolean> ALERT_START = Setting.toggle(PREFIX + "alert_start", false);
    public static final Setting<Long> SOON_MINUTES = Setting.wholeNumber(PREFIX + "soon_minutes", 10, 0, 60);

    private static final ValueKey<Card> CARD = ValueKey.of("fire_sale.card", Card.class);
    private static final ValueKey<Boolean> SHOW = ValueKey.of("fire_sale.happening", Boolean.class);
    private FeatureContext context;
    private FireSaleBook book;
    private InstantSource clock;
    private Settings settings;
    private Subscription ticker;
    private ValuePublisher<Card> card;
    private ValuePublisher<Boolean> show, active;
    private ValuePublisher<Long> count, seconds, left, total, unread;
    private ValuePublisher<String> item;

    @Override
    public void activate(FeatureContext ctx) {
        context = ctx;
        var values = ctx.service(Values.class);
        clock = ctx.service(InstantSource.class);
        settings = ctx.service(Settings.class);
        settings.get(ALERT_START);
        settings.get(SOON_MINUTES);
        book = BOOKS.of(values);
        ctx.own(() -> {
            if (!settings.get(ENABLED)) BOOKS.forget(values);
        });
        card = ctx.own(values.publish(CARD));
        show = ctx.own(values.publish(SHOW));
        active = publish("active", Boolean.class);
        count = publish("count", Long.class);
        seconds = publish("starts_seconds", Long.class);
        left = publish("left", Long.class);
        total = publish("total", Long.class);
        unread = publish("unread", Long.class);
        item = publish("item", String.class);
        ctx.own(ctx.service(Hud.class).add(HudWidget.builder("everyday.fire_sale")
                .name("Fire Sale").hiddenByDefault().show(Show.WHEN_ACTIVE).rows(2)
                .takesTurns("everyday.mayor", 5)
                .happening(r -> r.get(SHOW).orElse(false))
                .content(r -> r.get(CARD).map(Card::draw).orElse(Element.EMPTY))
                .preview(CARD, new Card(List.of(new Stock("Sled Penguin", OptionalLong.of(1256), 3000)), 1, "", 0))
                .build()));
        ctx.own(settings.onChange(WATCH, ignored -> refresh(Optional.empty())));
        ctx.own(settings.onChange(LOW_PERCENT, ignored -> refresh(Optional.empty())));
        ctx.on(TabWidgetChanged.class, change -> {
            if (change.name().equalsIgnoreCase("Fire Sales") && change.widget().isPresent()) refresh(change.widget());
        });
        refresh(ctx.service(SkyblockState.class).tabList().widget("Fire Sales"));
    }

    private <T> ValuePublisher<T> publish(String name, Class<T> type) {
        return context.own(context.service(Values.class).publish(ValueKey.of("fire_sale." + name, type)));
    }

    private void refresh(Optional<TabWidget> widget) {
        long now = clock.instant().getEpochSecond();
        boolean started = widget.isPresent() && book.record(FireSaleRead.read(widget.get()), now);
        var sale = book.current(now);
        if (sale == null) {
            clear();
            return;
        }
        if (ticker == null) ticker = context.scheduler().every(20, () -> update(clock.instant().getEpochSecond()));
        sale.count().ifPresentOrElse(count::set, count::clear);
        if (sale.unread() > 0) unread.set(sale.unread());
        else unread.clear();
        if (sale.stocks().isEmpty()) {
            item.clear();
            left.clear();
            total.clear();
            update(now);
            return;
        }

        var names = Arrays.stream(settings.get(WATCH).toLowerCase(Locale.ROOT).split(","))
                .map(String::strip).filter(s -> !s.isEmpty()).toList();
        var matches = sale.stocks().stream().filter(stock -> {
            String name = stock.item().toLowerCase(Locale.ROOT);
            return names.stream().anyMatch(name::contains);
        }).toList();
        Stock first = matches.isEmpty() ? sale.stocks().getFirst() : matches.getFirst();
        item.set(first.item());
        first.left().ifPresentOrElse(left::set, left::clear);
        total.set(first.total());
        active.set(true);
        seconds.clear();
        if (started) {
            fire("started", sale.count().isPresent() ? Map.of("count", sale.count().getAsLong()) : Map.of());
            if (settings.get(ALERT_START)) notice("Fire Sale started");
        }
        long threshold = settings.get(LOW_PERCENT);
        for (Stock stock : matches) {
            if (stock.left().orElse(1) == 0) continue; // Sold out: nothing left to act on.
            boolean announced = book.first(stock.item(), false, now);
            if (announced) {
                fire("watched", fields(stock));
                notice(stock.item() + " on sale" + (stock.left().isPresent()
                        ? " · " + number(stock.left().getAsLong()) + " of " + number(stock.total()) + " left" : ""));
            }
            if (threshold > 0 && stock.left().isPresent()
                    && stock.left().getAsLong() <= stock.total() / 100 * threshold + stock.total() % 100 * threshold / 100
                    && book.first(stock.item(), true, now)) {
                fire("low", fields(stock));
                // The first notice already named the stock.
                if (!announced) notice(stock.item() + " · " + number(stock.left().getAsLong()) + " left");
            }
        }
        update(now);
    }

    private static Map<String, Object> fields(Stock stock) {
        return stock.left().isPresent()
                ? Map.of("item", stock.item(), "left", stock.left().getAsLong(), "total", stock.total())
                : Map.of("item", stock.item(), "total", stock.total());
    }

    private void fire(String event, Map<String, Object> fields) {
        context.service(Triggers.class).fire(Id.of("fire_sale." + event), fields);
    }

    private void notice(String text) {
        context.service(Alerts.class).notice("ENCHANTED_BLAZE_POWDER|minecraft:blaze_powder", text, 4);
    }

    private void update(long now) {
        var sale = book.current(now);
        if (sale == null) {
            clear();
            return;
        }
        show.set(book.happening(now, settings.get(SOON_MINUTES)));
        if (!sale.stocks().isEmpty()) {
            long extra = sale.count().orElse(0) - sale.stocks().size();
            long age = book.age(now);
            card.set(new Card(sale.stocks(), extra, "", age > 600 ? age / 60 : 0));
        } else if (sale.starts().isPresent() && book.remaining(now) > 0) {
            active.set(false);
            seconds.set(book.remaining(now));
            card.set(new Card(List.of(), 0, book.countdown(now), 0));
        } else {
            active.clear();
            seconds.clear();
            card.clear();
        }
    }

    private void clear() {
        if (ticker != null) {
            ticker.close();
            ticker = null;
        }
        card.clear();
        show.clear();
        active.clear();
        count.clear();
        seconds.clear();
        item.clear();
        left.clear();
        total.clear();
        unread.clear();
    }

    private static String number(long value) {
        return String.format(Locale.US, "%,d", value);
    }

    private record Card(List<Stock> stocks, long extra, String countdown, long minutes) {
        Element draw() {
            if (!countdown.isEmpty()) return Ui.card(Ui.keyRow("Fire Sale", countdown));
            List<Element> rows = new ArrayList<>();
            for (Stock stock : stocks) {
                rows.add(Ui.row(stock.item(), stock.left().isPresent()
                        ? number(stock.left().getAsLong()) + "/" + number(stock.total()) + " left"
                        : number(stock.total()) + " in total"));
                stock.left().ifPresent(n -> rows.add(Ui.meter((float) n / stock.total())));
            }
            if (minutes > 0) rows.add(Ui.hint("Seen " + minutes + "m ago"));
            long items = stocks.size() + Math.max(0, extra);
            return Ui.card(Ui.header("Fire Sale", Ui.value(items + (items == 1 ? " item" : " items"))), rows);
        }
    }
}
