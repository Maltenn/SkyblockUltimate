package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.Told;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.ListEditor;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.AlertList.Alert;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

/**
 * Tells the player once when a price they named is reached, on the Bazaar or as lowest BIN. It only reads
 * the prices the mod downloads anyway, so it speaks while the game runs and never buys or sells.
 */
@RegisterFeature(id = "items.price_alerts")
public final class PriceAlerts implements Feature, ModCommands.Command {
    private static final String ID = "items.price_alerts";
    public static final Setting<String> LIST = Setting.text(ID + ".list", "");
    /** Written by the feature itself, see {@link AlertLog}. */
    public static final Setting<String> LOG = Setting.text(ID + ".log", "").more();
    private static final String HELP = "No alerts yet. Try /sbu alert booster cookie below 9m";
    /** A warp restarts the feature while the price is still there. */
    private static final Told TOLD = new Told(Duration.ofHours(6));

    private Settings settings;
    private Prices prices;
    private Alerts alerts;
    private Triggers triggers;
    private SkyblockState state;
    private ListEditor editor;
    private InstantSource clock;
    private Told.News news;
    private List<Alert> list = List.of();
    private final Set<String> met = new HashSet<>();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        state = context.service(SkyblockState.class);
        editor = context.service(ListEditor.class);
        clock = context.service(InstantSource.class);
        news = TOLD.open(context);
        met.clear();
        list = AlertList.parse(settings.get(LIST));
        context.own(settings.onChange(LIST, text -> {
            var before = list;
            list = AlertList.parse(text);
            before.stream().filter(old -> !list.contains(old)).forEach(old -> alerts.settled(old.saved()));
            check();
        }));
        context.on(PricesUpdated.class, ignored -> check());
        context.own(context.service(ModCommands.class).add(context.featureId(), "alert", this));
        check();
    }

    private void check() {
        var keys = new HashSet<String>();
        var reached = new ArrayList<String>();
        var fired = new ArrayList<AlertLog.Fired>();
        for (Alert alert : list) {
            // With the target: a changed alert is a new one.
            String key = alert.saved();
            keys.add(key);
            var price = AlertList.price(alert.id(), alert.below(), prices);
            if (price.isEmpty() || !(price.getAsDouble() > 0)) continue;
            double now = price.getAsDouble();
            if (alert.met(now)) {
                // The price is there but the market is too small: wait, and say it when both are there.
                if (!met.contains(key) && !AlertList.enough(alert, prices)) continue;
                // Said before this warp: the same news, not a new one. Asked each time, so it stays fresh while the price stays.
                boolean old = news.again(key);
                if (!met.add(key) || old) continue;
                String name = AlertList.name(alert.id(), prices);
                String words = name + " is " + Format.coins(now);
                if (!alerts.hold(key, words, true)) reached.add(words);
                fired.add(new AlertLog.Fired(clock.instant().getEpochSecond(), alert.id(), alert.below(), now));
                triggers.fire(Id.of("items.price_alert"), Map.of("item", name, "item_id", alert.id(),
                        "price", now, "target", alert.target(), "side", alert.below() ? "below" : "above"));
            } else if (alert.left(now)) {
                // Also when it was reached before a warp, which this activation knows only through the news.
                met.remove(key);
                alerts.settled(key);
                news.over(key);
            }
        }
        met.retainAll(keys);
        if (fired.isEmpty()) return;
        fired.addAll(AlertLog.parse(settings.get(LOG)));
        settings.set(LOG, AlertLog.save(fired));
        if (reached.isEmpty()) return;
        var text = new StringJoiner(" · ");
        reached.stream().limit(2).forEach(text::add);
        if (reached.size() > 2) text.add("+" + (reached.size() - 2) + " more");
        alerts.notice(Ui.COIN, "Price alert · " + text, 6);
        alerts.sound(Alerts.Sound.PING);
    }

    @Override
    public List<String> suggest(String typed) {
        return List.of("list", "edit", "remove ", "clear", "booster cookie below 9m",
                "enchanted diamond below 1200 volume 50k", "history");
    }

    @Override
    public String run(String input) {
        String text = input.strip();
        int space = text.indexOf(' ');
        String action = space < 0 ? text : text.substring(0, space);
        String rest = space < 0 ? "" : text.substring(space + 1).strip();
        switch (action) {
            case "", "list" -> { return list(); }
            case "edit" -> {
                if (!editor.open(new AlertEditList(settings, prices, clock))) throw new IllegalArgumentException("The editor cannot open right now");
                return "";
            }
            case "history" -> {
                if (rest.equals("clear")) settings.set(LOG, "");
                else if (!rest.isEmpty()) throw new IllegalArgumentException("Type /sbu alert history or /sbu alert history clear");
                return history();
            }
            case "clear" -> {
                boolean sure = rest.equalsIgnoreCase("confirm");
                if (!rest.isEmpty() && !sure) throw new IllegalArgumentException("That removes every alert. For one: /sbu alert remove " + rest);
                int count = list.size();
                if (count > 0 && !sure) return "This deletes " + (count == 1 ? "your 1 alert" : "all " + count + " alerts")
                        + ". To do it: /sbu alert clear confirm";
                settings.set(LIST, "");
                return count == 0 ? HELP : "Removed " + count + (count == 1 ? " alert" : " alerts");
            }
            case "remove" -> {
                if (list.isEmpty()) throw new IllegalArgumentException(HELP);
                String id = AlertList.item(rest, prices);
                var kept = list.stream().filter(alert -> !alert.id().equals(id)).toList();
                if (kept.size() == list.size()) {
                    throw new IllegalArgumentException("No alert for " + AlertList.name(id, prices) + ". See /sbu alert list");
                }
                settings.set(LIST, AlertList.save(kept));
                return "Removed the alert for " + AlertList.name(id, prices);
            }
            default -> { return add(text); }
        }
    }

    private String add(String text) {
        var typed = AlertList.typed(text);
        String id = typed.item().isEmpty() ? open() : AlertList.item(typed.item(), prices);
        var alert = AlertList.possible(new Alert(id, typed.below(), typed.target(), typed.traded(), typed.amount()), prices);
        var now = AlertList.price(id, alert.below(), prices);
        settings.set(LIST, AlertList.save(AlertList.with(list, alert)));
        var line = new StringJoiner(" · ");
        line.add("Alert: " + AlertList.name(id, prices) + " " + alert.words());
        line.add(now.isPresent() ? "now " + Format.coins(now.getAsDouble()) : "no price yet");
        if (!alert.plain()) {
            AlertList.traded(id, prices).ifPresent(count -> line.add(Format.shortNumber(count) + " traded a day"));
        }
        AlertList.week(id, alert.below(), prices).ifPresent(line::add);
        return line.toString();
    }

    /** The product of the open Bazaar page. */
    private String open() {
        return state.menu().flatMap(menu -> BazaarMenus.openProduct(menu, prices))
                .orElseThrow(() -> new IllegalArgumentException("Say which item: /sbu alert booster cookie below 9m"));
    }

    private String history() {
        var log = AlertLog.parse(settings.get(LOG));
        if (log.isEmpty()) return "No alert has gone off yet";
        long now = clock.instant().getEpochSecond();
        var lines = new StringJoiner("\n");
        for (var fired : log) lines.add(AlertList.name(fired.id(), prices) + " was " + Format.coins(fired.price()) + " · " + fired.ago(now));
        return lines.toString();
    }

    private String list() {
        if (list.isEmpty()) return HELP;
        var lines = new StringJoiner("\n");
        for (Alert alert : list) {
            var now = AlertList.price(alert.id(), alert.below(), prices);
            lines.add(AlertList.name(alert.id(), prices) + " " + alert.words()
                    + (now.isPresent() ? " · now " + Format.coins(now.getAsDouble()) : " · no price yet"));
        }
        return lines.toString();
    }
}
