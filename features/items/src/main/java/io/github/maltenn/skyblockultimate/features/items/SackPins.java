package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.StringJoiner;
import java.util.stream.Collectors;

@RegisterFeature(id = "items.sack_pins")
public final class SackPins implements Feature {
    private static final String ID = "items.sack_pins";
    public static final Setting<String> ITEMS = Setting.text(ID + ".items", "").main();
    public static final Setting<String> FILL = Setting.choice(ID + ".fill", "recent", "recent", "none");
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 6, 1, 12);
    public static final Setting<String> DETAIL = Setting.choice(ID + ".detail", "rate", "rate", "value", "fill");
    public static final Setting<String> PRICE = Setting.choice(ID + ".price", "market",
            "market", "insta_sell", "sell_order", "npc", "off");
    public static final Setting<Long> WINDOW = Setting.wholeNumber(ID + ".window_minutes", 10, 1, 60);
    public static final Setting<Long> FLASH = Setting.wholeNumber(ID + ".flash_seconds", 4, 0, 30);
    public static final Setting<Boolean> GOAL_ALERT = Setting.toggle(ID + ".goal_alert", true);
    public static final Setting<Boolean> LOW_ALERT = Setting.toggle(ID + ".low_alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);

    static final ValueKey<Double> VALUE = ValueKey.of(ID + "_value", Double.class);
    static final ValueKey<Long> COUNT = ValueKey.of(ID + "_count", Long.class);
    static final ValueKey<Long> UNRESOLVED = ValueKey.of(ID + "_unresolved", Long.class);
    static final ValueKey<Long> LOW = ValueKey.of(ID + "_low", Long.class);
    static final ValueKey<Long> DONE = ValueKey.of(ID + "_goals_done", Long.class);
    static final ValueKey<String> TEXT = ValueKey.of(ID + "_text", String.class);
    static final ValueKey<String> LAST = ValueKey.of(ID + "_last_change", String.class);
    private record Card(String coins, List<Element> body, boolean happening) {}
    private static final ValueKey<Card> CARD = ValueKey.of(ID + "_card", Card.class);

    private ValuePublisher<Double> value;
    private ValuePublisher<Long> count, unresolved, low, done;
    private ValuePublisher<String> text, last;
    private ValuePublisher<Card> card;
    private Card shown;
    private Settings settings;
    private Prices prices;
    private Alerts alerts;
    private OneVoice voice;
    private Triggers triggers;
    private InstantSource clock;
    private Tracker saved;
    private String profile;
    private TextMatch summary;
    private PinList pins;
    private SackBook book = new SackBook();
    private PinBoard board = new PinBoard();
    /** Rates cover up to an hour of changes. */
    private static final AcrossWarps<PinBoard> BOARDS = new AcrossWarps<>(PinBoard::new);
    /** The counts go on here while Sack contents is off and saves none. */
    private static final class Mirror { private SackBook book; }
    private static final AcrossWarps<Mirror> MIRRORS = new AcrossWarps<>(Mirror::new);
    private final List<SackMessage.Early> early = new ArrayList<>();
    private SkyblockState state;
    private Values values;

    public SackPins() {}

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        state = context.service(SkyblockState.class);
        saved = context.service(Trackers.class).tracker(Id.of("items.sack_contents"));
        values = context.service(Values.class);
        value = context.own(values.publish(VALUE));
        count = context.own(values.publish(COUNT));
        unresolved = context.own(values.publish(UNRESOLVED));
        low = context.own(values.publish(LOW));
        done = context.own(values.publish(DONE));
        text = context.own(values.publish(TEXT));
        last = context.own(values.publish(LAST));
        card = context.own(values.publish(CARD));
        pins = PinList.parse(settings.get(ITEMS));
        context.own(settings.onChange(ITEMS, ignored -> {
            pins = PinList.parse(settings.get(ITEMS));
            last.clear();
            refresh(Map.of());
        }));
        for (var setting : List.of(FILL, ROWS, DETAIL, PRICE, WINDOW, FLASH, GOAL_ALERT, LOW_ALERT, SOUND)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> refresh(Map.of())));
        }
        context.own(context.service(Hud.class).add(widget()));
        context.on(ProfileChanged.class, e -> {
            if (e.previous().isPresent()) reset(null);
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresentOrElse(this::identify, () -> reset(null))));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.own(triggers.listen(Id.of("items.sacks_forget"), ignored -> {
            if (board != null) board.forget();
            MIRRORS.of(values).book = null;
            reset(profile);
        }));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), SackPatterns.SUMMARY, m -> summary = m));
        context.on(ChatReceived.class, this::receive);
        context.on(MenuChanged.class, e -> e.menu().ifPresent(this::menu));
        state.menu().ifPresent(this::menu);
        context.on(ItemKeyPressed.class, event -> {
            if (event.action().equals("pin")) pin(event);
        });
        context.on(PricesUpdated.class, ignored -> {
            if (shown != null) refresh(Map.of());
        });
        context.scheduler().every(20, () -> {
            long now = clock.millis();
            if (board.due(now)) render(board.rows(now), shown.coins());
        });
    }

    private void reset(String id) {
        profile = id;
        summary = null;
        early.clear();
        shown = null;
        book = new SackBook();
        board = new PinBoard();
        for (var publisher : List.of(value, count, unresolved, low, done, text, last, card)) publisher.clear();
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        var waiting = List.copyOf(early);
        reset(id);
        board = BOARDS.of(values, id);
        var mirror = MIRRORS.of(values, id);
        if (mirror.book != null && !settings.get(SackBook.SAVED)) book = mirror.book;
        else restore();
        mirror.book = book;
        refresh(Map.of());
        for (var one : waiting) apply(one.summary(), one.hover(), one.millis());
        state.menu().ifPresent(this::menu);
    }

    private void restore() {
        SackCodec.decodeMeta(saved.label("sacks").orElse(""), saved.label("meta").orElse("0")).ifPresent(meta -> {
            for (String slug : meta.slugs()) {
                saved.label("sack." + slug).flatMap(s -> SackCodec.decode(slug, s))
                        .ifPresent(data -> book.restore(slug, data.sack(), data.entries()));
            }
            book.lastUnaccountedMillis = meta.lastUnaccountedMillis();
        });
    }

    private void menu(Menu menu) {
        if (profile == null) return;
        SackReading.read(menu, prices::idForName).ifPresent(reading -> {
            book.apply(reading, clock.millis());
            refresh(Map.of());
        });
    }

    /** The key over an item: pins it, or takes it off again. */
    private void pin(ItemKeyPressed event) {
        if (profile == null) return;
        String id = event.item().map(SkyblockItem::id).orElse("");
        String name = WikiTitles.clean(event);
        var entry = book.find(id).or(() -> book.findName(name));
        boolean listed = PinList.parse(settings.get(ITEMS)).pins().stream()
                .anyMatch(p -> p.query().equalsIgnoreCase(name) || p.query().equalsIgnoreCase(id));
        if (entry.isEmpty() && !listed) {
            alerts.urgent(name.isEmpty() ? "Point at an item" : name + " is in no sack you opened", 2);
            return;
        }
        boolean first = pins.pins().isEmpty();
        PinList.toggle(settings.get(ITEMS), entry.flatMap(SackBook.Entry::id).orElse(id), name).ifPresentOrElse(next -> {
            settings.set(ITEMS, next.text());
            alerts.urgent((next.pinned() ? "Pinned " : "Unpinned ") + name
                    + (next.pinned() && first ? " · card in /sbu hud" : ""), 2);
        }, () -> alerts.urgent("No room for more than " + PinList.MOST + " pins", 2));
    }

    private void receive(ChatReceived event) {
        TextMatch match = summary;
        summary = null;
        if (match == null || !match.text().equals(event.text())) return;
        if (profile == null) early.add(new SackMessage.Early(match, event.hover(), clock.millis()));
        else apply(match, event.hover(), clock.millis());
    }

    private void apply(TextMatch match, List<String> rows, long now) {
        var hover = SackMessage.readable(rows) ? rows : List.<String>of();
        var message = SackMessage.parse(match, hover, prices, "market");
        Map<String, Long> before = new HashMap<>();
        for (var row : message.rows()) {
            // A newly recognised id can replace a name-only key in the same update.
            var old = book.find(row.id()).or(() -> book.findName(row.name())
                    .filter(e -> row.id().isEmpty() || e.id().isEmpty()));
            old.ifPresent(e -> {
                before.put(e.key(), e.amount());
                if (!row.id().isEmpty()) before.put(row.id(), e.amount());
            });
        }
        var changes = book.apply(message, now);
        before.putAll(changes.before());
        Map<String, Long> deltas = new LinkedHashMap<>();
        for (String key : changes.changed()) {
            book.find(key).ifPresent(e -> {
                long delta = e.amount() - before.getOrDefault(key, 0L);
                if (delta != 0) deltas.put(key, delta);
            });
        }
        board.changed(deltas, now);
        refresh(deltas);
    }

    private String sourceLabel() {
        String mode = settings.get(PRICE);
        return mode.equals("npc") || (mode.equals("market") && prices.valuation() == Valuation.NPC) ? " NPC" : "";
    }

    private OptionalDouble price(String id) {
        return switch (settings.get(PRICE)) {
            case "insta_sell" -> prices.bazaarSell(id);
            case "sell_order" -> prices.bazaarBuy(id);
            case "npc" -> prices.npcSell(id);
            default -> prices.worthOf(id);
        };
    }

    private void refresh(Map<String, Long> deltas) {
        if (profile == null) return;
        long now = clock.millis();
        boolean off = settings.get(PRICE).equals("off");
        board.resolve(pins.pins(), book, off ? Map.of() : book.prices(this::price),
                settings.get(FILL).equals("recent"), settings.get(ROWS), settings.get(WINDOW), settings.get(FLASH), now);
        var rows = board.rows(now);
        var names = new StringJoiner(" · ");
        var priced = new HashSet<String>();
        double total = 0;
        boolean partial = false;
        long resolved = 0, under = 0, reached = 0;
        for (var row : rows) {
            if (row.filled() || row.entry().isEmpty()) continue;
            var e = row.entry().get();
            resolved++;
            if (row.state() == PinBoard.State.LOW) under++;
            if (row.pin().goal().isPresent() && e.amount() >= row.pin().goal().getAsLong()) reached++;
            if (priced.add(e.key())) {
                if (Double.isFinite(row.value())) total += row.value();
                else partial = true;
            }
            names.add(e.name() + " " + amount(e));
        }
        if (off || (partial && total == 0)) value.clear();
        else value.set(total);
        count.set(resolved);
        unresolved.set(pins.pins().size() - resolved);
        low.set(under);
        done.set(reached);
        text.set(names.toString());
        render(rows, off ? "" : partial && total == 0 ? "No price" : Format.coins(total) + (partial ? "+" : "") + sourceLabel());
        if (deltas.isEmpty()) return;
        List<News> news = new ArrayList<>();
        for (var row : rows) {
            if (row.filled() || row.entry().isEmpty()) continue;
            var e = row.entry().get();
            Long delta = deltas.get(e.key());
            if (delta != null) moved(row.pin(), e, delta, news);
        }
        // One message can move several pins, and there is one line above the action bar.
        if (news.size() == 1) alerts.line(news.getFirst().what() + " · " + news.getFirst().stock(), 3);
        else if (!news.isEmpty()) alerts.line(news.stream().limit(3).map(News::what).collect(Collectors.joining(" · "))
                + (news.size() > 3 ? " · +" + (news.size() - 3) + " more" : ""), 3);
    }

    private record News(String what, String stock) {}

    private void moved(PinList.Pin pin, SackBook.Entry e, long delta, List<News> news) {
        String id = e.id().orElse("");
        long n = e.amount(), previous = n - delta;
        long goal = pin.goal().orElse(-1), mark = pin.low().orElse(-1);
        last.set(signed(delta) + " " + e.name());
        boolean certain = !book.inDoubt(e) && e.certainty() != SackBook.Certainty.LOWER_BOUND;
        triggers.fire(Id.of("items.sack_pin_changed"), Map.of("item", e.name(), "item_id", id,
                "delta", delta, "amount", n, "goal", goal, "certain", certain));
        String stock = certain ? SackCard.number(n) : amount(e);
        if (previous < goal && n >= goal) {
            triggers.fire(Id.of("items.sack_pin_goal"), Map.of("item", e.name(), "item_id", id, "amount", n, "goal", goal));
            if (settings.get(GOAL_ALERT)) {
                news.add(new News(e.name() + " goal reached", stock));
                voice.tell(OneVoice.sackGoal(e.name()));
            }
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        }
        if (previous >= mark && n < mark) {
            triggers.fire(Id.of("items.sack_pin_low"), Map.of("item", e.name(), "item_id", id, "amount", n, "low", mark));
            if (settings.get(LOW_ALERT)) news.add(new News(e.name() + " low", stock + " left"));
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
        }
    }

    private String amount(SackBook.Entry e) {
        return (book.inDoubt(e) ? "~" : "") + SackCard.number(e.amount()) + SackCard.more(book, e);
    }

    private static String signed(long delta) {
        return (delta > 0 ? "+" : "−") + SackCard.number(Math.abs(delta));
    }

    private HudWidget widget() {
        return HudWidget.builder(ID).name("Pinned sack items").hiddenByDefault().show(Show.WHEN_ACTIVE)
                .activity(CARD).happening(r -> r.get(CARD).map(Card::happening).orElse(false))
                .placement(Placement.below(Id.of("items.sack_contents"), 4)).content(SackPins::content)
                .onClick(() -> settings.set(DETAIL, switch (settings.get(DETAIL)) {
                    case "rate" -> "value";
                    case "value" -> "fill";
                    default -> "rate";
                }))
                .preview(CARD, new Card("124k", List.of(
                        Ui.itemRow("COAL", "Coal ×8,400", Span.of("+120 ", Tone.SUCCESS.text()),
                                Span.of("+8k/h", Tone.NEUTRAL.text())),
                        Ui.meter(0.84f), Ui.hint("Goal in 12m"),
                        Ui.itemRow("ENCHANTED_DIAMOND", "Enchanted Diamond ×90", ""),
                        Ui.itemRow("REDSTONE", "Redstone ×300", "")), true)).build();
    }

    static Element content(ValueReader values) {
        var data = values.get(CARD).orElse(null);
        if (data == null) return Element.EMPTY;
        return Ui.card(Ui.header("Pinned items", data.coins.isEmpty() ? Element.EMPTY :
                Ui.value(data.coins + (data.coins.equals("No price") ? "" : " coins"))), data.body);
    }

    private void render(List<PinBoard.Row> rows, String coins) {
        List<Element> body = new ArrayList<>();
        boolean recent = false, happening = false;
        for (var row : rows) {
            if (row.entry().isEmpty()) {
                body.add(Ui.hint(row.pin().query() + " · open its sack once"));
                continue;
            }
            var e = row.entry().get();
            if (row.filled()) {
                if (!recent) body.add(Ui.hint("Recent"));
                recent = true;
            }
            boolean danger = row.state() == PinBoard.State.LOW;
            happening |= danger || row.flashDelta() != 0;
            List<Span> spans = new ArrayList<>();
            if (danger) spans.add(Span.of(SackCard.times(book, e) + " ", Tone.DANGER.text()));
            if (row.flashDelta() != 0) spans.add(Span.of(signed(row.flashDelta()) + " ",
                    (row.flashDelta() > 0 ? Tone.SUCCESS : Tone.NEUTRAL).text()));
            spans.add(Span.of(detail(row, e), Tone.NEUTRAL.text()));
            body.add(Ui.itemRow(e.id().orElse("minecraft:chest"), danger ? e.name() : e.name() + " " + SackCard.times(book, e),
                    spans.toArray(Span[]::new)));
            row.pin().goal().ifPresent(goal -> body.add(Ui.meter(Math.min(1, (float) e.amount() / goal),
                    e.amount() >= goal ? Tone.SUCCESS : Tone.ACCENT)));
            row.secondsToGoal().ifPresent(s -> body.add(Ui.hint("Goal in " +
                    (s < 60 ? s + "s" : s < 3600 ? s / 60 + "m" : s / 3600 + "h"))));
        }
        if (body.isEmpty()) body.add(Ui.hint("Pick items in /sbu settings pinned sack items"));
        if (pins.errors() > 0) body.add(Ui.hint(pins.errors() + (pins.errors() == 1 ? " entry" : " entries") + " not understood: write Coal:20k<10"));
        var next = new Card(coins, List.copyOf(body), happening);
        if (!next.equals(shown)) {
            shown = next;
            card.set(next);
        }
    }

    private String detail(PinBoard.Row row, SackBook.Entry e) {
        return switch (settings.get(DETAIL)) {
            case "value" -> Double.isFinite(row.value()) ? Format.coins(row.value()) + " coins"
                    : settings.get(PRICE).equals("off") ? "" : "No price";
            case "fill" -> e.fill() < 0 ? "Size unknown" : (e.approx() ? "~" : "") + Math.round(e.fill() * 100) + "% full";
            default -> row.perHour().isEmpty() ? "" : (row.perHour().getAsDouble() > 0 ? "+" : "")
                    + Format.shortNumber(row.perHour().getAsDouble()) + "/h";
        };
    }
}
