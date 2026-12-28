package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import static io.github.maltenn.skyblockultimate.features.items.TradeSlots.Side.*;

@RegisterFeature(id = "items.trade_value")
public final class TradeValue implements Feature {
    private static final String PREFIX = "items.trade_value.";
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 3, 0, 8);
    public static final Setting<Boolean> MARK = Setting.toggle(PREFIX + "mark_slots", true);
    public static final Setting<Boolean> AVG = Setting.toggle(PREFIX + "avg_check", true);
    public static final Setting<Long> AVG_PERCENT = Setting.wholeNumber(PREFIX + "avg_percent", 30, 5, 90).onlyIf(AVG);
    public static final Setting<Long> WARN = Setting.wholeNumber(PREFIX + "warn_percent", 10, 0, 100);
    public static final Setting<Long> MIN = Setting.wholeNumber(PREFIX + "warn_min_loss", 1_000_000, 0, Long.MAX_VALUE).main();
    public static final Setting<Long> SECONDS = Setting.wholeNumber(PREFIX + "change_seconds", 10, 2, 60);
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "alert", true);

    private final TradeWatch watch = new TradeWatch();
    private final Map<Integer, SlotDecoration> marks = new HashMap<>();
    private final List<ValuePublisher<?>> live = new ArrayList<>();
    private ValuePublisher<Boolean> open;
    private ValuePublisher<String> partner;
    private ValuePublisher<Double> give, get, net, percent, sessionNet;
    private ValuePublisher<Long> unknown, giveCoins, getCoins, seconds, sessionCount;
    private Prices prices;
    private Settings settings;
    private InstantSource clock;
    private ItemUpgrades upgrades;
    private Triggers triggers;
    private Alerts alerts;
    private Instant lastAlert;
    private String name;
    private static final class Session { long count; double sum; }
    private static final AcrossWarps<Session> SESSIONS = new AcrossWarps<>(Session::new);
    private Session session = new Session();

    private <T> ValuePublisher<T> publish(FeatureContext context, String key, Class<T> type) {
        var publisher = context.own(context.service(Values.class).publish(ValueKey.of("trade." + key, type)));
        live.add(publisher);
        return publisher;
    }

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        upgrades = ItemValue.upgrades(context);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        Values values = context.service(Values.class);
        sessionCount = context.own(values.publish(ValueKey.of("trade.session_count", Long.class)));
        sessionNet = context.own(values.publish(ValueKey.of("trade.session_net", Double.class)));
        open = publish(context, "open", Boolean.class);
        partner = publish(context, "partner", String.class);
        give = publish(context, "give_value", Double.class);
        get = publish(context, "get_value", Double.class);
        net = publish(context, "net", Double.class);
        percent = publish(context, "net_percent", Double.class);
        unknown = publish(context, "unpriced", Long.class);
        giveCoins = publish(context, "give_coins", Long.class);
        getCoins = publish(context, "get_coins", Long.class);
        seconds = publish(context, "changed_seconds", Long.class);
        values.get(SkyblockValues.PROFILE_ID).ifPresent(id -> session = SESSIONS.of(values, id));
        reset();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            session = id.map(profile -> SESSIONS.of(values, profile)).orElseGet(Session::new);
            reset();
        }));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) session = new Session();
            reset();
        });
        context.on(MenuChanged.class, e -> {
            if (e.menu().filter(TradeValue::trade).isEmpty()) {
                if (name != null) {
                    clear();
                    watch.close(clock.instant()).ifPresent(this::log);
                }
            } else if (e.opened()) start(e.menu().get());
        });
        context.service(SkyblockState.class).menu().filter(TradeValue::trade).ifPresent(this::start);
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), TradePatterns.COMPLETED,
                match -> watch.completed(match.group("partner"), clock.instant()).ifPresent(this::log)));
        context.own(chat.on(context.featureId(), TradePatterns.CANCELLED, match -> watch.cancel(clock.instant())));
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel));
        context.own(context.service(SlotOverlays.class).addMenuSlots(context.featureId(), (slot, menu) ->
                trade(menu) && settings.get(MARK) ? Optional.ofNullable(marks.get(slot.slot())) : Optional.empty()));
    }

    private static boolean trade(Menu menu) { return menu.type().equals("player_trade"); }

    private void clear() {
        live.forEach(ValuePublisher::clear);
        marks.clear();
        name = null;
    }

    private void reset() {
        clear();
        watch.reset();
        lastAlert = null;
        sessionCount.set(session.count);
        sessionNet.set(session.sum);
    }

    private void start(Menu menu) {
        clear();
        name = TradeSlots.partner(menu.title());
        watch.open(name, clock.instant());
        open.set(true);
        partner.set(name);
        triggers.fire(Id.of("trade.opened"), Map.of("partner", name));
    }

    private void log(TradeWatch.Completed completed) {
        var quote = completed.quote();
        sessionCount.set(++session.count);
        sessionNet.set(session.sum += quote.net());
        triggers.fire(Id.of("trade.completed"), Map.of("partner", completed.partner(), "give", quote.you().amount(),
                "get", quote.them().amount(), "net", quote.net(), "unpriced", quote.unpriced()));
    }

    private Element panel(MenuContents contents) {
        var menu = contents.menu().filter(TradeValue::trade);
        if (menu.isEmpty()) return Element.EMPTY;
        Instant now = clock.instant();
        var costs = ItemValue.counted(upgrades, settings.get(ItemValue.STARS));
        var quote = TradeQuote.of(menu.get(), contents.items(), prices, costs,
                settings.get(AVG) ? settings.get(AVG_PERCENT) : Long.MAX_VALUE);
        if (name == null) return content(quote, watch, settings, prices, now);
        var events = watch.accept(quote, now, settings.get(MIN), settings.get(WARN),
                side -> side.reprice(prices, costs));
        marks.clear();
        for (var side : List.of(quote.you(), quote.them())) {
            for (var entry : side.entries()) {
                if (entry.unpriced()) marks.put(entry.slot(), SlotDecoration.text("?", SlotText.GOLD));
            }
        }
        watch.difference().or(() -> watch.recent(THEM, now, settings.get(SECONDS)).filter(c -> !watch.hideRecent()))
                .filter(c -> !quote.partial()).ifPresent(change -> {
            for (var item : change.added()) {
                if (quote.them().entries().stream().anyMatch(e -> e.slot() == item.slot() && e.id().equals(item.id()))) {
                    marks.put(item.slot(), SlotDecoration.text("!", SlotText.RED));
                }
            }
        });
        if (!quote.partial()) {
            watch.difference().ifPresent(change -> {
                if (change.coinsDelta() < 0) {
                    for (int slot : quote.them().coinSlots()) marks.put(slot, SlotDecoration.text("!", SlotText.RED));
                }
                if (watch.firstSwitch()) triggers.fire(Id.of("trade.switched"), Map.of("partner", name,
                        "added", names(change.added()), "removed", names(change.removed()),
                        "value_change", change.valueDelta(), "coins_change", change.coinsDelta()));
                // Says more than a drop a moment ago, and comes once, so it does not wait.
                if (watch.firstAlert()) {
                    lastAlert = null;
                    alert(now, "Trade offer switched");
                }
            });
            give.set(quote.you().amount());
            get.set(quote.them().amount());
            net.set(quote.net());
            quote.percent().ifPresentOrElse(percent::set, percent::clear);
            unknown.set(quote.unpriced());
            giveCoins.set(quote.you().coins());
            getCoins.set(quote.them().coins());
            watch.changedSeconds(now).ifPresent(seconds::set);
            events.changes().forEach(this::changed);
            if (events.badDeal()) triggers.fire(Id.of("trade.bad_deal"), Map.of("partner", name,
                    "net", quote.net(), "percent", quote.percent().orElseThrow()));
        }
        return content(quote, watch, settings, prices, now);
    }

    private static String names(List<TradeQuote.Entry> items) {
        return items.stream().limit(3).map(TradeQuote.Entry::name).collect(Collectors.joining(", "));
    }

    private void changed(TradeWatch.Change change) {
        triggers.fire(Id.of("trade.changed"), Map.of("side", change.side() == THEM ? "them" : "you",
                "partner", name, "added", names(change.added()), "removed", names(change.removed()),
                "value_change", change.valueDelta(), "coins_change", change.coinsDelta()));
        // Also while they put their last offer back: taking something out again is no refill. A switch has its own alert.
        if (change.side() == THEM && change.valueDelta() < 0 && -change.valueDelta() >= settings.get(MIN)
                && watch.difference().isEmpty()) {
            alert(change.at(), "Their offer dropped by " + Format.coins(-change.valueDelta()));
        }
    }

    private void alert(Instant now, String title) {
        if (settings.get(ALERT) && (lastAlert == null || !now.isBefore(lastAlert.plusSeconds(3)))) {
            lastAlert = now;
            alerts.title(title, 1.5);
            alerts.sound(Alerts.Sound.PING);
        }
    }

    static Element content(TradeQuote quote, TradeWatch watch, Settings settings, Prices prices, Instant now) {
        if (!quote.partial() && quote.you().entries().isEmpty() && quote.them().entries().isEmpty()
                && quote.you().coins() == 0 && quote.them().coins() == 0) return Element.EMPTY;
        boolean uncertain = quote.you().uncertain() || quote.them().uncertain() || quote.partial();
        String sign = quote.net() >= 0 ? "+" : "";
        String net = sign + Format.coins(quote.net());
        if (!uncertain && quote.percent().isPresent()) net += " (" + sign + Format.shortNumber(quote.percent().getAsDouble()) + "%)";
        boolean undecided = quote.partial() || (quote.net() >= 0 ? quote.you().uncertain() : quote.them().uncertain());
        // While something unknown could turn the trade around, the balance has no colour: the rows say what is missing.
        Tone tone = undecided ? Tone.NEUTRAL : quote.net() >= 0 ? Tone.SUCCESS
                : quote.bad(settings.get(MIN), settings.get(WARN)) ? Tone.DANGER : Tone.WARNING;
        var rows = new ArrayList<Element>();
        if (quote.partial()) rows.add(Ui.hint("Reading trade..."));
        for (var grid : List.of(YOU, THEM)) {
            var side = grid == YOU ? quote.you() : quote.them();
            rows.add(Ui.row(grid == YOU ? "You give" : "You get", side.display(), Tone.NEUTRAL));
            boolean comparing = grid == THEM && watch.hideRecent();
            var displayed = comparing ? watch.difference() : watch.recent(grid, now, settings.get(SECONDS));
            displayed.filter(c -> !comparing || !quote.partial()).ifPresent(change -> {
                if (comparing) rows.add(Ui.chip("Not the same as before", Tone.DANGER));
                else rows.add(Ui.chip("Changed " + Format.shortNumber(change.age(now)) + "s ago",
                        grid == THEM ? Tone.DANGER : Tone.INFO));
                var details = new ArrayList<String>();
                for (var item : change.removed()) details.add("−" + item.label() + price(item, " "));
                if (comparing && details.size() > 2) {
                    int more = details.size() - 1;
                    details.subList(1, details.size()).clear();
                    details.add("−" + more + " more");
                }
                for (var item : change.added()) details.add("+" + item.label() + price(item, " "));
                if (change.coinsDelta() != 0) details.add((change.coinsDelta() > 0 ? "+" : "−")
                        + "Coins " + Format.coins(Math.abs(change.coinsDelta())));
                if (comparing && details.size() > 4) {
                    int more = details.size() - 3;
                    details.subList(3, details.size()).clear();
                    details.add("and " + more + " more");
                }
                for (int i = 0; i < details.size(); i += 2) {
                    rows.add(Ui.hint(String.join(" · ", details.subList(i, Math.min(i + 2, details.size())))));
                }
            });
            if (grid == THEM && !quote.partial() && !watch.lacking().isEmpty()) {
                var names = watch.lacking();
                rows.add(Ui.hint("Last time also: " + String.join(", ", names.subList(0, Math.min(2, names.size())))
                        + (names.size() > 2 ? " and " + (names.size() - 2) + " more" : "")));
            }
            if (side.coins() > 0) rows.add(Ui.row("Coins", Format.coins(side.coins())));
            // Items without a price are named once, below the others.
            var priced = side.entries().stream().filter(e -> !e.unpriced()).toList();
            int shown = Math.min(settings.get(ROWS).intValue(), priced.size());
            for (var item : priced.subList(0, shown)) rows.add(Ui.itemRow(item.icon(), item.label(), price(item, "")));
            if (shown > 0 && shown < priced.size()) {
                var rest = priced.subList(shown, priced.size());
                rows.add(Ui.row("+" + Format.shortNumber(rest.size()) + " more",
                        Format.coins(rest.stream().mapToDouble(TradeQuote.Entry::value).sum())
                                + (rest.stream().anyMatch(TradeQuote.Entry::unknownExtra) ? "+" : "")));
            }
            if (side.unpriced() > 0) {
                rows.add(Ui.value("No price for", Tone.WARNING));
                int more = side.unpriced() - 3;
                rows.add(Ui.hint(String.join(", ", side.unpricedNames().stream().limit(3).toList())
                        + (more > 0 ? " and " + more + " more" : "")));
            }
            if (side.npcOnly() > 0) rows.add(Ui.chip("NPC price only", Tone.WARNING));
            side.suspicious().stream().max(Comparator.comparingDouble(e -> Math.abs(e.deviation(prices))))
                    .ifPresent(e -> {
                        double difference = e.deviation(prices);
                        rows.add(Ui.chip("BIN " + Format.shortNumber(Math.abs(difference))
                                + (difference < 0 ? "% below" : "% above") + " usual price", Tone.WARNING));
                        rows.add(Ui.hint(e.name()));
                    });
        }
        freshness(quote, prices, now).ifPresent(text -> rows.add(Ui.hint(text)));
        return Ui.card(Ui.header(null, "Trade", Ui.value(net, tone)), rows);
    }

    private static String price(TradeQuote.Entry entry, String before) {
        return entry.unpriced() ? "" : before + Format.coins(entry.value()) + (entry.unknownExtra() ? "+" : "");
    }

    private static Optional<String> freshness(TradeQuote quote, Prices prices, Instant now) {
        boolean bazaar = false, bin = false;
        for (var side : List.of(quote.you(), quote.them())) {
            for (var item : side.entries()) {
                bazaar |= item.upgraded() || prices.bazaarSell(item.id()).isPresent() || item.unpriced();
                bin |= prices.lowestBin(item.id()).isPresent() || item.unpriced();
            }
        }
        if ((bazaar && prices.bazaarUpdated().isEmpty()) || (bin && prices.lowestBinUpdated().isEmpty())) {
            return Optional.of("Prices may be out of date");
        }
        Instant oldest = bazaar ? prices.bazaarUpdated().orElseThrow() : now;
        if (bin && prices.lowestBinUpdated().orElseThrow().isBefore(oldest)) oldest = prices.lowestBinUpdated().orElseThrow();
        Duration age = Duration.between(oldest, now);
        if (age.compareTo(Duration.ofMinutes(30)) <= 0) return Optional.empty();
        return Optional.of("Prices " + (age.toHours() > 0 ? Format.shortNumber(age.toHours()) + "h"
                : Format.shortNumber(age.toMinutes()) + "m") + " old");
    }
}
