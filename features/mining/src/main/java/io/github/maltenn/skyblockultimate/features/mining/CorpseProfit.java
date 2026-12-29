package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.CorpseLedger.amount;
import static io.github.maltenn.skyblockultimate.features.mining.CorpseLedger.signed;
import static io.github.maltenn.skyblockultimate.features.mining.MiningTab.compact;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.CorpsePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RegisterFeature(id = "mining.corpse_profit", islands = {MiningTab.MINESHAFT, MiningTab.DWARVEN_MINES})
public final class CorpseProfit implements Feature {
    private static final String PREFIX = "mining.corpse_profit.";
    public static final Setting<Boolean> CHAT = Setting.toggle(PREFIX + "chat", true);
    public static final Setting<Boolean> VALUABLE_ALERT = Setting.toggle(PREFIX + "valuable_alert", true);
    public static final Setting<Long> VALUABLE = Setting.wholeNumber(PREFIX + "valuable", 1_000_000, 0, 1_000_000_000);
    public static final Setting<String> KEY_PRICE = Setting.choice(PREFIX + "key_price", "buy", "buy", "sell");
    public static final Setting<Double> POWDER_COINS = Setting.number(PREFIX + "powder_coins", 0, 0, 1000);
    public static final Setting<Boolean> ONLY_MINESHAFT = Setting.toggle(PREFIX + "only_mineshaft", false);

    static final ValueKey<Long> PROFIT = ValueKey.of("mining.corpse_profit", Long.class);
    static final ValueKey<Long> RATE = ValueKey.of("mining.corpse_profit_per_hour", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("mining.corpse_profit_total", Long.class);
    static final ValueKey<Long> CORPSES = ValueKey.of("mining.corpses", Long.class);
    static final ValueKey<String> LAST = ValueKey.of("mining.corpse_last", String.class);
    static final ValueKey<Long> LAST_PROFIT = ValueKey.of("mining.corpse_last_profit", Long.class);
    static final ValueKey<String> KEYS = ValueKey.of("mining.corpse_keys", String.class);
    static final ValueKey<Long> POWDER = ValueKey.of("mining.corpse_powder", Long.class);
    static final ValueKey<String> TOP = ValueKey.of("mining.corpse_top", String.class);
    private static final ValueKey<Boolean> HIDDEN = ValueKey.of("mining.corpse_hidden", Boolean.class);
    private static final ValueKey<String> KEY_ROW = ValueKey.of("mining.corpse_key_row", String.class);

    /** Which totals miss loot without an NPC price: this session, and this profile. */
    private record Partial(Set<CorpseType> session, Set<CorpseType> profile) {
        static final Partial NONE = new Partial(Set.of(), Set.of());
    }
    private static final ValueKey<Partial> PARTIAL = ValueKey.of("mining.corpse_partial", Partial.class);

    static ValueKey<Long> key(CorpseType type, String field) {
        return ValueKey.of("mining.corpse_" + type.id() + "_" + field, Long.class);
    }

    private record Bucket(ValuePublisher<Long> count, ValuePublisher<Long> profit, ValuePublisher<Long> average) {}
    private final Map<CorpseType, Bucket> buckets = new EnumMap<>(CorpseType.class);
    private final Map<CorpseType, LootLog> logs = new EnumMap<>(CorpseType.class);
    private LootLog log;
    private CorpseLoot reader = new CorpseLoot();
    private Tracker tracker;
    private Settings settings;
    private Prices prices;
    private Alerts alerts;
    private OneVoice voice;
    private Scheduler scheduler;
    private Triggers triggers;
    private ValuePublisher<Long> profit, rate, total, corpses, lastProfit, powder;
    private ValuePublisher<String> last, keys, top, keyRow;
    private ValuePublisher<Partial> partial;

    @Override
    public void activate(FeatureContext context) {
        tracker = context.service(Trackers.class).tracker(Id.of("mining_corpse"));
        log = new LootLog(tracker, "log");
        var kinds = new LinkedHashMap<String, LootLog>();
        for (CorpseType type : CorpseType.values()) {
            logs.put(type, new LootLog(tracker, "log_" + type.id()));
            if (type != CorpseType.UNKNOWN) kinds.put(type.label(), logs.get(type));
        }
        context.own(context.service(ModCommands.class).add(context.featureId(), "corpses",
                new LootCommand("corpses", "corpse", log, kinds)));
        context.own(tracker.onReset(this::publish));
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        scheduler = context.scheduler();
        triggers = context.service(Triggers.class);
        settings = context.service(Settings.class);
        settings.get(CHAT);
        settings.get(VALUABLE_ALERT);
        settings.get(VALUABLE);
        settings.get(KEY_PRICE);
        settings.get(POWDER_COINS);
        Values values = context.service(Values.class);
        profit = context.own(values.publish(PROFIT));
        rate = context.own(values.publish(RATE));
        total = context.own(values.publish(TOTAL));
        corpses = context.own(values.publish(CORPSES));
        last = context.own(values.publish(LAST));
        lastProfit = context.own(values.publish(LAST_PROFIT));
        keys = context.own(values.publish(KEYS));
        keyRow = context.own(values.publish(KEY_ROW));
        powder = context.own(values.publish(POWDER));
        top = context.own(values.publish(TOP));
        partial = context.own(values.publish(PARTIAL));
        for (CorpseType type : CorpseType.values()) {
            buckets.put(type, new Bucket(context.own(values.publish(key(type, "count"))),
                    context.own(values.publish(key(type, "profit"))), context.own(values.publish(key(type, "average")))));
        }
        var hidden = context.own(values.publish(HIDDEN));
        Runnable visibility = () -> hidden.set(settings.get(ONLY_MINESHAFT)
                && !MiningTab.MINESHAFT.equals(values.get(SkyblockValues.ISLAND).orElse("")));
        visibility.run();
        context.own(settings.onChange(ONLY_MINESHAFT, ignored -> visibility.run()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            reader = new CorpseLoot();
            visibility.run();
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> refreshSession()));
        context.own(triggers.listen(Id.of("mining.corpse_reset"), ignored -> {
            tracker.resetSession();
            refreshSession();
        }));
        InstantSource clock = context.service(InstantSource.class);
        ChatPatterns chat = context.service(ChatPatterns.class);
        for (var pattern : CorpsePatterns.ALL) {
            context.own(chat.on(context.featureId(), pattern,
                    line -> reader.accept(line, clock.instant()).ifPresent(this::looted)));
        }
        context.scheduler().every(5, () -> reader.expire(clock.instant()).ifPresent(this::looted));
        refreshSession();
        context.own(context.service(Hud.class).add(HudWidget.builder("mining.corpse_profit").hiddenByDefault()
                .name("hud.mining.corpse_profit")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, -8, 72, 1f))
                .content(CorpseProfit::content).activity(PROFIT, CORPSES)
                .preview(PROFIT, 1_240_000L).preview(RATE, 3_100_000L).preview(CORPSES, 6L)
                .preview(KEYS, "3 used · 1 saved · −114k").preview(KEY_ROW, "−114k · 1 saved")
                .preview(POWDER, 36_500L).preview(TOP, "Frozen Scute 1.1M · Glacite Jewel 95k")
                .preview(key(CorpseType.UMBER, "count"), 4L).preview(key(CorpseType.UMBER, "profit"), 1_200_000L)
                .preview(key(CorpseType.UMBER, "average"), 300_000L)
                .preview(key(CorpseType.LAPIS, "count"), 2L).preview(key(CorpseType.LAPIS, "profit"), 40_000L)
                .preview(key(CorpseType.LAPIS, "average"), 20_000L).build()));
    }

    private void refreshSession() {
        reader = new CorpseLoot();
        last.clear();
        lastProfit.clear();
        publish();
    }

    private void looted(CorpseLoot.Looted block) {
        var entry = CorpseLedger.quote(block, prices, settings.get(KEY_PRICE).equals("buy"), settings.get(POWDER_COINS));
        entry.recordTo(tracker);
        boolean known = !entry.missingKey() && !entry.partial();
        String best = entry.rewards().isEmpty() ? "" : entry.rewards().getFirst().name();
        for (var book : List.of(log, logs.get(block.type()))) {
            book.add(block.type().label(), block.items(), entry.profit(), known, best);
        }
        String type = block.type().id();
        last.set(block.type().label() + " " + entry.net());
        lastProfit.set(entry.profit());
        publish();
        if (settings.get(CHAT)) alerts.chat(block.type().label() + " corpse " + entry.net(), entry.hover());
        long items = 0;
        for (var reward : entry.rewards()) {
            items += reward.count();
            if (reward.value() <= settings.get(VALUABLE)) continue;
            triggers.fire(Id.of("mining.corpse_valuable"), Map.of("item", reward.name(), "count", reward.count(),
                    "value", reward.value(), "type", type));
            if (settings.get(VALUABLE_ALERT)) {
                voice.unlessPromised(scheduler, OneVoice.drop(reward.name()),
                        () -> alerts.notice("LAPIS_ARMOR_HELMET|minecraft:sea_lantern", reward.name() + "!", 3));
                alerts.sound(Alerts.Sound.RARE);
            }
        }
        triggers.fire(Id.of("mining.corpse_looted"), Map.of("type", type, "profit", entry.profit(),
                "loot", entry.loot(), "key_cost", entry.cost(), "key_saved", block.keySaved(),
                "powder", block.powder(), "items", items));
    }

    private void publish() {
        long count = 0, used = 0, saved = 0, cost = 0, missing = 0;
        var session = EnumSet.noneOf(CorpseType.class);
        var profile = EnumSet.noneOf(CorpseType.class);
        for (var pair : buckets.entrySet()) {
            String id = pair.getKey().id();
            Bucket bucket = pair.getValue();
            if (tracker.session(CorpseLedger.PARTIAL + id) > 0) session.add(pair.getKey());
            if (tracker.total(CorpseLedger.PARTIAL + id) > 0) profile.add(pair.getKey());
            long n = Math.round(tracker.session("corpses." + id));
            count += n;
            used += Math.round(tracker.session("keys." + id));
            saved += Math.round(tracker.session("keys_saved." + id));
            cost += Math.round(tracker.session("key_cost." + id));
            missing += Math.round(tracker.session("keys_unpriced." + id));
            bucket.count().set(n);
            bucket.profit().set(Math.round(tracker.session("loot." + id) - tracker.session("key_cost." + id)));
            double all = tracker.total("corpses." + id);
            if (all == 0) bucket.average().clear();
            else bucket.average().set(Math.round((tracker.total("loot." + id) - tracker.total("key_cost." + id)) / all));
        }
        String charge = missing == 0 ? signed(-cost) : cost == 0 ? CorpseLedger.UNKNOWN : signed(-cost) + ", some unknown";
        partial.set(new Partial(Set.copyOf(session), Set.copyOf(profile)));
        // Keys nobody could buy have no cost to show, only a count.
        boolean uncharged = used > 0 && cost == 0 && missing == 0;
        String spent = used + " used · " + saved + " saved";
        keys.set(uncharged ? spent : spent + " · " + charge);
        keyRow.set((uncharged ? used + " used" : charge) + (saved > 0 ? " · " + saved + " saved" : ""));
        corpses.set(count);
        profit.set(Math.round(tracker.session("coins")));
        total.set(Math.round(tracker.total("coins")));
        rate.set(Math.round(tracker.perHour("coins")));
        powder.set(Math.round(tracker.session("powder")));
        top.set(tracker.sessionCounters().stream().filter(k -> k.startsWith("item."))
                .sorted(Comparator.comparingDouble(tracker::session).reversed().thenComparing(String::compareTo))
                .limit(3).map(k -> k.substring(5) + " " + compact(Math.round(tracker.session(k))))
                .collect(Collectors.joining(" · ")));
    }

    static Element content(ValueReader values) {
        if (values.get(HIDDEN).orElse(false) || values.get(CORPSES).orElse(0L) == 0) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        long net = values.get(PROFIT).orElse(0L);
        Tone tone = net > 0 ? Tone.SUCCESS : net < 0 ? Tone.DANGER : Tone.NEUTRAL;
        long hourly = values.get(RATE).orElse(0L);
        Partial partial = values.get(PARTIAL).orElse(Partial.NONE);
        rows.add(Ui.row("Profit", Span.of(amount(net, !partial.session().isEmpty()), tone.text()),
                Span.of(Ui.perHour(hourly, compact(hourly)), ThemeTokens.HUD_LABEL)));
        for (CorpseType type : CorpseType.values()) {
            long count = values.get(key(type, "count")).orElse(0L);
            if (count > 0) rows.add(Ui.row(type.label() + " ×" + count,
                    amount(values.get(key(type, "profit")).orElse(0L), partial.session().contains(type))));
        }
        rows.add(Ui.row("Key cost", values.get(KEY_ROW).orElse("")));
        rows.add(Ui.row("Powder value", signed(values.get(POWDER).orElse(0L))));
        values.get(TOP).ifPresent(s -> MiningTab.topRows(s, rows));
        for (CorpseType type : CorpseType.values()) {
            values.get(key(type, "average")).ifPresent(avg -> rows.add(Ui.row("Avg " + type.label(),
                    amount(avg, partial.profile().contains(type)))));
        }
        return Ui.card(Ui.header("Corpses"), rows);
    }
}
