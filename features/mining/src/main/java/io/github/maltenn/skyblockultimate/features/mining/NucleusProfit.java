package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.track.CountedOnce;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import static io.github.maltenn.skyblockultimate.features.mining.CorpseLedger.amount;
import static io.github.maltenn.skyblockultimate.features.mining.CorpseLedger.signed;
import static io.github.maltenn.skyblockultimate.features.mining.MiningTab.compact;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.NucleusPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RegisterFeature(id = "mining.nucleus_profit", islands = {MiningTab.CRYSTAL_HOLLOWS})
public final class NucleusProfit implements Feature {
    private static final String ID = "mining.nucleus_profit";
    public static final Setting<Boolean> CHAT = Setting.toggle(ID + ".chat", true);
    public static final Setting<Boolean> VALUABLE_ALERT = Setting.toggle(ID + ".valuable_alert", true);
    public static final Setting<Long> VALUABLE = Setting.wholeNumber(ID + ".valuable", 1_000_000, 0, 1_000_000_000);
    public static final Setting<String> COST_PRICE = Setting.choice(ID + ".cost_price", "buy", "buy", "sell");
    public static final Setting<Boolean> JUNGLE_KEY = Setting.toggle(ID + ".jungle_key", true).more();
    public static final Setting<Boolean> GOBLIN_EGG = Setting.toggle(ID + ".goblin_egg", true).more();
    public static final Setting<String> SAPPHIRE = Setting.choice(ID + ".sapphire", "auto", "auto", "parts", "apparatus", "none").more();
    public static final Setting<Double> POWDER_COINS = Setting.number(ID + ".powder_coins", 0, 0, 1000);
    public static final Setting<Long> HOVER_MIN = Setting.wholeNumber(ID + ".hover_min", 20_000, 0, 1_000_000).onlyIf(CHAT);
    public static final Setting<Boolean> ONLY_NUCLEUS = Setting.toggle(ID + ".only_nucleus", false).more();

    static final ValueKey<Long> PROFIT = ValueKey.of(ID, Long.class);
    static final ValueKey<Long> RATE = ValueKey.of(ID + "_per_hour", Long.class);
    static final ValueKey<Long> RUNS = ValueKey.of(ID + "_runs", Long.class);
    static final ValueKey<Long> PER_RUN = ValueKey.of(ID + "_per_run", Long.class);
    static final ValueKey<Long> COST = ValueKey.of(ID + "_cost", Long.class);
    static final ValueKey<Long> POWDER = ValueKey.of(ID + "_powder", Long.class);
    static final ValueKey<String> TOP = ValueKey.of(ID + "_top", String.class);
    static final ValueKey<String> LAST = ValueKey.of(ID + "_last", String.class);
    static final ValueKey<Long> LAST_COINS = ValueKey.of(ID + "_last_coins", Long.class);
    static final ValueKey<Long> RUN_SECONDS = ValueKey.of(ID + "_run_seconds", Long.class);
    static final ValueKey<Long> RUN_PER_HOUR = ValueKey.of(ID + "_run_per_hour", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of(ID + "_total", Long.class);
    static final ValueKey<Long> RUNS_TOTAL = ValueKey.of(ID + "_runs_total", Long.class);
    static final ValueKey<Long> AVERAGE = ValueKey.of(ID + "_average", Long.class);
    static final ValueKey<Long> BEST = ValueKey.of(ID + "_best", Long.class);
    static final ValueKey<Long> AVERAGE_SECONDS = ValueKey.of(ID + "_average_seconds", Long.class);
    static final ValueKey<Boolean> WAITING = ValueKey.of(ID + "_waiting", Boolean.class);
    static final ValueKey<String> UNPRICED = ValueKey.of(ID + "_unpriced", String.class);
    static final ValueKey<Boolean> HIDDEN = ValueKey.of(ID + "_hidden", Boolean.class);

    /** Which totals miss loot without an NPC price: this session, and this profile. */
    private record Partial(boolean session, boolean profile) {}
    private static final ValueKey<Partial> PARTIAL = ValueKey.of(ID + "_partial", Partial.class);

    private ValuePublisher<Partial> partial;
    private boolean profilePartial;
    private ValuePublisher<Long> profit;
    private ValuePublisher<Long> rate;
    private ValuePublisher<Long> runs;
    private ValuePublisher<Long> perRun;
    private ValuePublisher<Long> cost;
    private ValuePublisher<Long> powder;
    private ValuePublisher<String> top;
    private ValuePublisher<String> last;
    private ValuePublisher<Long> lastCoins;
    private ValuePublisher<Long> runSeconds;
    private ValuePublisher<Long> runPerHour;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> runsTotal;
    private ValuePublisher<Long> average;
    private ValuePublisher<Long> best;
    private ValuePublisher<Long> averageSeconds;
    private ValuePublisher<Boolean> waiting;
    private ValuePublisher<String> unpriced;
    private ValuePublisher<Boolean> hidden;
    private Tracker tracker;
    private LootLog log;
    private Prices prices;
    private Settings settings;
    private InstantSource clock;
    private Triggers triggers;
    private Alerts alerts;
    private NucleusLoot reader = new NucleusLoot();
    private NucleusRunClock timer = new NucleusRunClock();
    private final NucleusCosts costs = new NucleusCosts();
    private long seconds;
    private NucleusLedger pending;
    private int books;
    private Instant deadline;
    private long sessionRuns;
    private long profileRuns;
    private long profileCoins;

    @Override
    public void activate(FeatureContext context) {
        tracker = context.service(Trackers.class).tracker(Id.of("mining_nucleus_profit"));
        log = new LootLog(tracker, "log");
        context.own(context.service(ModCommands.class).add(context.featureId(), "nucleus",
                new LootCommand("nucleus", "Nucleus run", log, Map.of())));
        context.own(tracker.onReset(() -> {
            finish(true); // its quote is no longer in the session, so a book found now must not replace it
            publish();
        }));
        prices = context.service(Prices.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        Values values = context.service(Values.class);
        profit = context.own(values.publish(PROFIT));
        partial = context.own(values.publish(PARTIAL));
        rate = context.own(values.publish(RATE));
        runs = context.own(values.publish(RUNS));
        perRun = context.own(values.publish(PER_RUN));
        cost = context.own(values.publish(COST));
        powder = context.own(values.publish(POWDER));
        top = context.own(values.publish(TOP));
        last = context.own(values.publish(LAST));
        lastCoins = context.own(values.publish(LAST_COINS));
        runSeconds = context.own(values.publish(RUN_SECONDS));
        runPerHour = context.own(values.publish(RUN_PER_HOUR));
        total = context.own(values.publish(TOTAL));
        runsTotal = context.own(values.publish(RUNS_TOTAL));
        average = context.own(values.publish(AVERAGE));
        best = context.own(values.publish(BEST));
        averageSeconds = context.own(values.publish(AVERAGE_SECONDS));
        waiting = context.own(values.publish(WAITING));
        unpriced = context.own(values.publish(UNPRICED));
        hidden = context.own(values.publish(HIDDEN));
        settings.get(CHAT);
        settings.get(HOVER_MIN);
        settings.get(VALUABLE);
        settings.get(VALUABLE_ALERT);
        settings.get(POWDER_COINS);
        config();
        Runnable visibility = () -> hidden.set(settings.get(ONLY_NUCLEUS)
                && HollowsZone.of(values.get(SkyblockValues.AREA).orElse("").strip()) != HollowsZone.NUCLEUS);
        visibility.run();
        context.own(settings.onChange(ONLY_NUCLEUS, ignored -> visibility.run()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> visibility.run()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            finish(false);
            reader = new NucleusLoot();
            timer = new NucleusRunClock();
            costs.clear();
            refreshSession();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> finish(true)));
        context.own(triggers.listen(Id.of(ID + "_reset"), ignored -> {
            finish(true);
            tracker.resetSession();
            refreshSession();
        }));
        ChatPatterns chat = context.service(ChatPatterns.class);
        CountedOnce counted = CountedOnce.of(context);
        for (var pattern : List.of(NucleusProfitPatterns.LOOT, NucleusProfitPatterns.REWARD, ChestPatterns.END)) {
            context.own(chat.on(context.featureId(), pattern, this::line));
        }
        context.own(chat.on(context.featureId(), NucleusProfitPatterns.PROFESSOR, costs::professor));
        for (var pattern : List.of(NucleusPatterns.HEADER, NucleusPatterns.PLACED, NucleusPatterns.KEEPER)) {
            context.own(chat.on(context.featureId(), pattern, ignored -> timer.activity(clock.instant())));
        }
        context.own(chat.on(context.featureId(), NucleusPatterns.BUNDLE, ignored -> timer.bundle(clock.instant())));
        context.own(chat.on(context.featureId(), NucleusProfitPatterns.BAL_SHARD, line -> {
            long count = line.group("count") == null ? 1 : line.number("count");
            counted.claim(ProductNames.shard("Bal"), count);
            bal("Bal Shard", ProductNames.shard("Bal"), count);
        }));
        context.on(ItemGained.class, this::gain);
        context.scheduler().every(5, () -> {
            Instant now = clock.instant();
            reader.expire(now).ifPresent(this::close);
            if (pending != null && !now.isBefore(deadline)) finish(true);
            waiting.set(timer.waiting(now));
        });
        refreshSession();
        context.own(context.service(Hud.class).add(widget()));
        context.own(() -> finish(true));
    }

    private NucleusCosts.Config config() {
        return new NucleusCosts.Config(settings.get(JUNGLE_KEY), settings.get(GOBLIN_EGG),
                settings.get(SAPPHIRE), settings.get(COST_PRICE).equals("buy"));
    }

    private void line(TextMatch line) {
        Instant now = clock.instant();
        reader.accept(line, now).ifPresent(this::close);
        if (line.pattern() == NucleusProfitPatterns.LOOT) {
            finish(true);
            seconds = timer.loot(now).orElse(0);
            waiting.set(false);
        }
    }

    private void close(NucleusLoot.Block block) {
        pending = NucleusLedger.quote(block, costs.charge(config(), prices), prices, settings.get(POWDER_COINS), List.of());
        costs.clear();
        books = block.untypedBooks();
        deadline = clock.instant().plusSeconds(15);
        pending.recordTo(tracker, seconds);
        sessionRuns = Math.round(tracker.session("runs"));
        profileRuns = Math.round(tracker.total("runs"));
        profileCoins = Math.round(tracker.total("coins"));
        profilePartial = tracker.total(NucleusLedger.NPC_PARTIAL) > 0;
        if (books == 0) finish(true);
    }

    /** What Bal drops belongs to the runs, though it is in no bundle. */
    private void bal(String name, String id, long count) {
        long value = Math.round(CorpseLedger.price(prices, id) * count);
        tracker.add("count." + name, count);
        if (value > 0) tracker.add("item." + name, value);
        else tracker.add("unpriced." + name, count);
        tracker.add("coins", value);
        publish();
        triggers.fire(Id.of(ID + "_bal"), Map.of("item", name, "count", count, "value", value));
    }

    private void gain(ItemGained gain) {
        if (gain.priceKey().equals("BAL;3") || gain.priceKey().equals("BAL;4")) {
            bal(gain.priceKey().endsWith("4") ? "Legendary Bal" : "Epic Bal", gain.priceKey(), gain.count());
            return;
        }
        if (pending == null) return;
        if (!clock.instant().isBefore(deadline)) {
            finish(true);
            return;
        }
        if (!gain.name().equals("Enchanted Book") && !gain.priceKey().startsWith("ENCHANTMENT_")) return;
        var resolved = pending.resolve(prices, gain.priceKey());
        resolved.replaceQuote(tracker, pending);
        pending = resolved;
        profileCoins = Math.round(tracker.total("coins"));
        profilePartial = tracker.total(NucleusLedger.NPC_PARTIAL) > 0;
        if (--books == 0) finish(true);
    }

    private void finish(boolean sameProfile) {
        if (pending == null) return;
        var entry = pending;
        pending = null;
        String summary = entry.net() + (seconds > 0 ? " in " + NucleusLedger.time(seconds) : "");
        if (sameProfile) {
            log.add("Run", entry.rewards().stream().map(r -> new CorpseLoot.Item(r.name(), r.count())).toList(),
                    entry.profit(), !entry.partial(), entry.rewards().isEmpty() ? "" : entry.rewards().getFirst().name());
            last.set(summary);
            lastCoins.set(entry.profit());
            if (seconds > 0) {
                runSeconds.set(seconds);
                runPerHour.set(Math.round(entry.profit() * 3600.0 / seconds));
            } else {
                runSeconds.clear();
                runPerHour.clear();
            }
            publish();
        }
        if (settings.get(CHAT)) alerts.chat("Nucleus run " + summary, entry.hover(settings.get(HOVER_MIN), seconds)
                + "\nAverage " + amount(Math.round((double) profileCoins / profileRuns), profilePartial) + " over " + profileRuns
                + (profileRuns == 1 ? " run" : " runs"));
        long items = 0;
        for (var reward : entry.rewards()) {
            items += reward.count();
            if (reward.value() <= settings.get(VALUABLE)) continue;
            triggers.fire(Id.of(ID + "_valuable"), Map.of("item", reward.name(), "count", reward.count(), "value", reward.value()));
            if (settings.get(VALUABLE_ALERT)) {
                alerts.notice("JADE_CRYSTAL|minecraft:end_crystal", reward.name() + "!", 3);
                alerts.sound(Alerts.Sound.RARE);
            }
        }
        triggers.fire(Id.of(ID + "_run"), Map.of("profit", entry.profit(), "loot", entry.loot(), "cost", entry.cost(),
                "items", items, "seconds", seconds, "partial", entry.partial(), "runs", sessionRuns));
    }

    private void refreshSession() {
        last.clear();
        lastCoins.clear();
        runSeconds.clear();
        runPerHour.clear();
        waiting.set(timer.waiting(clock.instant()));
        publish();
    }

    private void publish() {
        long count = Math.round(tracker.session("runs"));
        runs.set(count);
        partial.set(new Partial(tracker.session(NucleusLedger.NPC_PARTIAL) > 0,
                tracker.total(NucleusLedger.NPC_PARTIAL) > 0));
        profit.set(Math.round(tracker.session("coins")));
        rate.set(Math.round(tracker.perHour("coins")));
        cost.set(Math.round(tracker.session("cost")));
        powder.set(Math.round(tracker.session("powder")));
        if (count > 0) perRun.set(Math.round(tracker.session("coins") / count));
        else perRun.clear();
        var counters = tracker.sessionCounters();
        top.set(counters.stream().filter(k -> k.startsWith("item."))
                .sorted(Comparator.comparingDouble(tracker::session).reversed().thenComparing(String::compareTo))
                .limit(3).map(k -> k.substring(5) + " " + compact(Math.round(tracker.session(k))))
                .collect(Collectors.joining(" · ")));
        unpriced.set(counters.stream().filter(k -> k.startsWith("unpriced.") && tracker.session(k) > 0)
                .map(k -> k.substring(9)).sorted().collect(Collectors.joining(", ")));
        total.set(Math.round(tracker.total("coins")));
        runsTotal.set(Math.round(tracker.total("runs")));
        if (tracker.total("runs") > 0) {
            average.set(Math.round(tracker.total("coins") / tracker.total("runs")));
            tracker.label("best").flatMap(SavedNumbers::whole).ifPresentOrElse(best::set, best::clear);
        } else {
            average.clear();
            best.clear();
        }
        double timed = tracker.total("timed_runs");
        if (timed > 0) averageSeconds.set(Math.round(tracker.total("run_seconds") / timed));
        else averageSeconds.clear();
    }

    private static HudWidget widget() {
        return HudWidget.builder(ID).hiddenByDefault().name("hud.mining.nucleus_profit").show(Show.WHEN_ACTIVE)
                .placement(Placement.below(Id.of("mining.gem_profit"), 4)).activity(PROFIT, RUNS, WAITING)
                .content(NucleusProfit::content).preview(PROFIT, 3_300_000L).preview(RATE, 1_900_000L)
                .preview(RUNS, 3L).preview(PER_RUN, 1_100_000L).preview(COST, 950_000L)
                .preview(LAST, "+1.2M · 9m 42s").preview(TOP, "Pickonimbus 2000 1.1M")
                .preview(BEST, 3_400_000L).preview(AVERAGE, 980_000L).build();
    }

    static Element content(ValueReader values) {
        long count = values.get(RUNS).orElse(0L);
        boolean waiting = values.get(WAITING).orElse(false);
        if (values.get(HIDDEN).orElse(false) || (count == 0 && !waiting)) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        var partial = values.get(PARTIAL).orElse(new Partial(false, false));
        if (count > 0) {
            long net = values.get(PROFIT).orElse(0L);
            Tone tone = net > 0 ? Tone.SUCCESS : net < 0 ? Tone.DANGER : Tone.NEUTRAL;
            long hourly = values.get(RATE).orElse(0L);
            rows.add(Ui.row("Profit", Span.of(amount(net, partial.session()), tone.text()),
                    Span.of(Ui.perHour(hourly, compact(hourly)), ThemeTokens.HUD_LABEL)));
            rows.add(Ui.row("Runs", count + " · avg " + amount(values.get(PER_RUN).orElse(0L), partial.session())));
            values.get(COST).filter(coins -> coins != 0).ifPresent(coins -> rows.add(Ui.row("Cost", signed(-coins))));
            values.get(LAST).ifPresent(s -> rows.add(Ui.row("Last run", s.replace(" · ", " in "))));
        }
        if (waiting) rows.add(Ui.row("Loot Bundle", "Not opened yet", Tone.SUCCESS));
        values.get(TOP).ifPresent(s -> MiningTab.topRows(s, rows));
        values.get(BEST).ifPresent(n -> rows.add(Ui.row("Best run", signed(n))));
        values.get(AVERAGE).ifPresent(n -> rows.add(Ui.row("Avg all time", amount(n, partial.profile()))));
        return Ui.card(Ui.header("Nucleus"), rows);
    }
}
