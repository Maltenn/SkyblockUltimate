package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuClick;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.NpcSalePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * What you bought from and sold to NPCs lately and what it cost. The chat line proves a trade; its cost is in the lore
 * of the slot that was clicked for it. {@code /sbu shops} lists them.
 */
@RegisterFeature(id = "items.npc_history")
public final class NpcHistory implements Feature, ModCommands.Command {
    public static final Setting<Boolean> PANEL = Setting.toggle("items.npc_history.panel", false);
    public static final Setting<Long> ROWS = Setting.wholeNumber("items.npc_history.rows", 5, 1, 15).onlyIf(PANEL);
    /** Longer than any lag between a click and its line. */
    private static final long CLICK = 5_000;
    private static final int LISTED = 10;

    private record Clicked(String name, long count, ShopTrade trade, long at) {}

    private Settings settings;
    private Values values;
    private Tracker tracker;
    private InstantSource clock;
    private Alerts alerts;
    private MenuPanels panels;
    /** Several, since a second click can come before the line of the first. */
    private final Deque<Clicked> clicks = new ArrayDeque<>();
    private NpcTrades trades;
    private String profile;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        panels = context.service(MenuPanels.class);
        clicks.clear();
        trades = null;
        profile = null;
        var state = context.service(SkyblockState.class);
        var prices = context.service(Prices.class);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.on(MenuClick.class, click -> state.menu().ifPresent(menu -> {
            // Bazaar and auctions have lines of their own, and lore that reads alike.
            if (menu.type().startsWith("bazaar") || menu.type().contains("auction")) return;
            menu.items().stream().filter(item -> item.slot() == click.slot()).findFirst()
                    .ifPresent(item -> ShopTrade.costs(item.lore(), prices::idForName).ifPresent(trade -> {
                        clicks.addFirst(new Clicked(item.name().strip(), Math.max(1, item.count()), trade, clock.millis()));
                        if (clicks.size() > 6) clicks.removeLast();
                    }));
        }));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), NpcHistoryPatterns.BOUGHT, this::bought));
        context.own(chat.on(context.featureId(), NpcSalePatterns.SOLD, line -> coins(NpcTrades.Kind.SOLD, line)));
        context.own(chat.on(context.featureId(), NpcSalePatterns.BUYBACK, line -> coins(NpcTrades.Kind.BACK, line)));
        context.own(panels.add(context.featureId(), this::panel));
        context.own(settings.onChange(PANEL, ignored -> panels.refresh()));
        context.own(settings.onChange(ROWS, ignored -> panels.refresh()));
        context.own(context.service(ModCommands.class).add(context.featureId(), "shops", this));
    }

    private void identify(String id) {
        if (id == null || id.equals(profile)) return;
        profile = id;
        trades = NpcTrades.decode(tracker.label("trades").orElse(""));
        // What was clicked before belongs to the profile that was left.
        clicks.clear();
        panels.refresh();
    }

    private void coins(NpcTrades.Kind kind, TextMatch line) {
        add(new NpcTrades.Trade(kind, line.group("item"), number(line.group("amount")), number(line.group("coins")),
                Map.of(), true, now()));
    }

    private void bought(TextMatch line) {
        String item = line.group("item");
        long amount = line.group("amount") == null ? 1 : number(line.group("amount"));
        if (line.group("coins") != null) {
            add(new NpcTrades.Trade(NpcTrades.Kind.BOUGHT, item, amount, number(line.group("coins")), Map.of(), true, now()));
            return;
        }
        long now = clock.millis();
        clicks.removeIf(click -> now - click.at > CLICK || click.at > now);
        long coins = 0;
        var parts = new TreeMap<String, Long>();
        boolean known = false;
        for (var click : clicks) {
            // The icon may carry its count in the name; a line for part of a stack is another trade.
            if (!click.name.equals(item) && !click.name.startsWith(item + " x") || amount % click.count != 0) continue;
            long times = amount / click.count;
            for (var cost : click.trade.costs()) {
                switch (cost) {
                    case ShopTrade.Coins c -> coins += Math.round(c.coins() * times);
                    case ShopTrade.Material m -> parts.merge(m.name(), m.amount() * times, Long::sum);
                }
            }
            known = click.trade.readable();
            break;
        }
        add(new NpcTrades.Trade(NpcTrades.Kind.BOUGHT, item, amount, coins, parts, known, now()));
    }

    private static long number(String text) {
        return Long.parseLong(text.replace(",", ""));
    }

    private long now() {
        return clock.millis() / 1000;
    }

    /** Nothing before the profile is known, and nothing while the player has paused the trackers. */
    private void add(NpcTrades.Trade trade) {
        if (trades == null || values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        if (!tracker.count(trade.kind() == NpcTrades.Kind.SOLD ? "earned" : "spent", trade.coins())) return;
        trades.add(trade);
        tracker.setLabel("trades", trades.encode());
        if (settings.get(PANEL)) panels.refresh();
    }

    private Element panel(MenuContents contents) {
        var menu = contents.menu().orElse(null);
        if (menu == null || trades == null || trades.isEmpty() || !settings.get(PANEL)) return Element.EMPTY;
        String island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        if (MenuFocusRules.group(menu, island) != MenuFocusRules.Group.NPC_SHOP) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        trades.all().stream().limit(settings.get(ROWS)).forEach(trade -> rows.add(Ui.row(trade.label(), trade.price(),
                trade.kind() == NpcTrades.Kind.SOLD ? Tone.SUCCESS : Tone.NEUTRAL)));
        return Ui.card(Ui.header("Last trades"), rows);
    }

    @Override
    public String run(String input) {
        if (trades == null) throw new IllegalArgumentException("Your SkyBlock profile is not known yet. Try again in a moment.");
        if (input.equalsIgnoreCase("clear")) {
            trades = new NpcTrades();
            tracker.removeLabel("trades");
            panels.refresh();
            return "Shop history cleared";
        }
        String words = input.toLowerCase(Locale.ROOT);
        var found = trades.all().stream().filter(trade -> trade.item().toLowerCase(Locale.ROOT).contains(words)).toList();
        if (found.isEmpty()) return input.isEmpty() ? "No trades at NPC shops yet" : "No trades with \"" + input + "\"";
        long now = now();
        found.stream().limit(LISTED).forEach(trade -> alerts.chat(trade.label() + " \u00B7 " + trade.price() + " \u00B7 "
                + ago(now - trade.at())));
        return "";
    }

    @Override
    public List<String> suggest(String typed) {
        return trades == null ? List.of() : trades.all().stream().map(NpcTrades.Trade::item).distinct().toList();
    }

    private static String ago(long seconds) {
        return seconds < 60 ? "just now" : SkyblockCalendar.countdown(Duration.ofSeconds(seconds / 60 * 60))
                .replace(" 0s", "").replace(" 0m", "").replace(" 0h", "") + " ago";
    }
}
