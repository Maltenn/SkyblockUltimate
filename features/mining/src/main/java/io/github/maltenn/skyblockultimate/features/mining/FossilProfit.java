package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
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
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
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
import io.github.maltenn.skyblockultimate.api.hud.Show;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Fossil Excavator profit, scrap spent and chisel charges. Does not solve the grid. */
@RegisterFeature(id = "mining.fossil_profit", islands = {MiningTab.DWARVEN_MINES})
public final class FossilProfit implements Feature {
    private static final String PREFIX = "mining.fossil_profit.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> CHAT = Setting.toggle(PREFIX + "chat", true);
    public static final Setting<Boolean> VALUABLE_ALERT = Setting.toggle(PREFIX + "valuable_alert", true);
    public static final Setting<Long> VALUABLE = Setting.wholeNumber(PREFIX + "valuable", 1_000_000, 0, 1_000_000_000);
    public static final Setting<Boolean> FOSSIL_ALERT = Setting.toggle(PREFIX + "fossil_alert", false);
    public static final Setting<String> SCRAP_PRICE = Setting.choice(PREFIX + "scrap_price", "buy", "buy", "sell", "free");
    public static final Setting<String> DUST_VALUE = Setting.choice(PREFIX + "dust_value", "scrap", "scrap", "none").more();
    public static final Setting<Double> POWDER_COINS = Setting.number(PREFIX + "powder_coins", 0, 0, 1000);
    public static final Setting<Long> HOVER_MIN = Setting.wholeNumber(PREFIX + "hover_min", 20_000, 0, 1_000_000).onlyIf(CHAT);
    public static final Setting<Boolean> ONLY_CENTER = Setting.toggle(PREFIX + "only_center", false).more();

    static final ValueKey<Long> PROFIT = ValueKey.of("mining.fossil_profit", Long.class);
    static final ValueKey<Long> PROFIT_PER_HOUR = ValueKey.of("mining.fossil_profit_per_hour", Long.class);
    static final ValueKey<Long> PROFIT_PER_DIG = ValueKey.of("mining.fossil_profit_per_dig", Long.class);
    static final ValueKey<Long> DIGS = ValueKey.of("mining.fossil_digs", Long.class);
    static final ValueKey<Long> EMPTY_DIGS = ValueKey.of("mining.fossil_empty_digs", Long.class);
    static final ValueKey<Long> FINDS = ValueKey.of("mining.fossil_finds", Long.class);
    static final ValueKey<Long> DUST = ValueKey.of("mining.fossil_dust", Long.class);
    static final ValueKey<Long> POWDER = ValueKey.of("mining.fossil_powder", Long.class);
    static final ValueKey<Long> CHARGES_USED = ValueKey.of("mining.fossil_charges_used", Long.class);
    static final ValueKey<Long> CHARGES_LEFT = ValueKey.of("mining.fossil_charges_left", Long.class);
    static final ValueKey<Long> SCRAP_USED = ValueKey.of("mining.fossil_scrap_used", Long.class);
    static final ValueKey<Long> SCRAP_FOUND = ValueKey.of("mining.fossil_scrap_found", Long.class);
    static final ValueKey<Long> LAST_PROFIT = ValueKey.of("mining.fossil_last_profit", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("mining.fossil_total", Long.class);
    static final ValueKey<Long> DIGS_TOTAL = ValueKey.of("mining.fossil_digs_total", Long.class);
    static final ValueKey<Long> BEST = ValueKey.of("mining.fossil_best", Long.class);
    static final ValueKey<Long> COST = ValueKey.of("mining.fossil_cost", Long.class);
    static final ValueKey<Long> DUST_COINS = ValueKey.of("mining.fossil_dust_coins", Long.class);
    static final ValueKey<String> LAST = ValueKey.of("mining.fossil_last", String.class);
    static final ValueKey<String> TOP = ValueKey.of("mining.fossil_top", String.class);
    static final ValueKey<String> UNPRICED = ValueKey.of("mining.fossil_unpriced", String.class);
    static final ValueKey<String> NAMES = ValueKey.of("mining.fossil_names", String.class);
    static final ValueKey<String> CHARGES = ValueKey.of("mining.fossil_charges", String.class);
    static final ValueKey<Double> CHARGES_AVG = ValueKey.of("mining.fossil_charges_avg", Double.class);
    static final ValueKey<Double> PROGRESS = ValueKey.of("mining.fossil_progress", Double.class);
    static final ValueKey<Boolean> HIDDEN = ValueKey.of("mining.fossil_hidden", Boolean.class);
    static final ValueKey<Boolean> SHOW = ValueKey.of("mining.fossil_show", Boolean.class);

    private final ChargeTrace trace = new ChargeTrace();
    private Optional<ChargeTrace.Usage> pending = Optional.empty();
    private FossilLoot reader = new FossilLoot();
    private Tracker tracker;
    private LootLog log;
    private Settings settings;
    private Prices prices;
    private Alerts alerts;
    private Triggers triggers;
    private Values values;
    private ValuePublisher<Long> profit;
    private ValuePublisher<Long> profitPerHour;
    private ValuePublisher<Long> profitPerDig;
    private ValuePublisher<Long> digs;
    private ValuePublisher<Long> emptyDigs;
    private ValuePublisher<Long> finds;
    private ValuePublisher<Long> dust;
    private ValuePublisher<Long> powder;
    private ValuePublisher<Long> chargesUsed;
    private ValuePublisher<Long> chargesLeft;
    private ValuePublisher<Long> scrapUsed;
    private ValuePublisher<Long> scrapFound;
    private ValuePublisher<Long> lastProfit;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> digsTotal;
    private ValuePublisher<Long> best;
    private ValuePublisher<Long> cost;
    private ValuePublisher<Long> dustCoins;
    private ValuePublisher<String> last;
    private ValuePublisher<String> top;
    private ValuePublisher<String> unpriced;
    private ValuePublisher<String> names;
    private ValuePublisher<String> charges;
    private ValuePublisher<Double> chargesAvg;
    private ValuePublisher<Double> progress;
    private ValuePublisher<Boolean> hidden;
    private ValuePublisher<Boolean> show;

    @Override
    public void activate(FeatureContext context) {
        tracker = context.service(Trackers.class).tracker(Id.of("mining_fossil_profit"));
        log = new LootLog(tracker, "log");
        context.own(context.service(ModCommands.class).add(context.featureId(), "fossils",
                new LootCommand("fossils", "excavation", log, Map.of())));
        context.own(tracker.onReset(this::publish));
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        settings.get(CHAT);
        settings.get(HOVER_MIN);
        settings.get(SCRAP_PRICE);
        settings.get(DUST_VALUE);
        settings.get(POWDER_COINS);
        settings.get(VALUABLE);
        settings.get(VALUABLE_ALERT);
        settings.get(FOSSIL_ALERT);
        settings.get(ONLY_CENTER);
        settings.get(HUD);
        profit = context.own(values.publish(PROFIT));
        profitPerHour = context.own(values.publish(PROFIT_PER_HOUR));
        profitPerDig = context.own(values.publish(PROFIT_PER_DIG));
        digs = context.own(values.publish(DIGS));
        emptyDigs = context.own(values.publish(EMPTY_DIGS));
        finds = context.own(values.publish(FINDS));
        dust = context.own(values.publish(DUST));
        powder = context.own(values.publish(POWDER));
        chargesUsed = context.own(values.publish(CHARGES_USED));
        chargesLeft = context.own(values.publish(CHARGES_LEFT));
        scrapUsed = context.own(values.publish(SCRAP_USED));
        scrapFound = context.own(values.publish(SCRAP_FOUND));
        lastProfit = context.own(values.publish(LAST_PROFIT));
        total = context.own(values.publish(TOTAL));
        digsTotal = context.own(values.publish(DIGS_TOTAL));
        best = context.own(values.publish(BEST));
        cost = context.own(values.publish(COST));
        dustCoins = context.own(values.publish(DUST_COINS));
        last = context.own(values.publish(LAST));
        top = context.own(values.publish(TOP));
        unpriced = context.own(values.publish(UNPRICED));
        names = context.own(values.publish(NAMES));
        charges = context.own(values.publish(CHARGES));
        chargesAvg = context.own(values.publish(CHARGES_AVG));
        progress = context.own(values.publish(PROGRESS));
        hidden = context.own(values.publish(HIDDEN));
        show = context.own(values.publish(SHOW));

        context.own(settings.onChange(ONLY_CENTER, ignored -> visibility()));
        context.own(settings.onChange(HUD, ignored -> visibility()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> visibility()));
        context.own(values.observe(ScrapTracker.SCRAPS_SESSION, ignored -> found()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> clearReaders()));
        context.own(triggers.listen(Id.of("mining.fossil_profit_reset"), ignored -> {
            tracker.resetSession();
            refresh();
        }));
        InstantSource clock = context.service(InstantSource.class);
        var title = new LineMatcher(FossilPatterns.MENU);
        context.on(MenuChanged.class, event -> {
            var menu = event.menu().filter(m -> title.matches(m.title().strip()));
            if (menu.isPresent()) trace.read(menu.get(), clock.millis());
            else trace.clear();
            live();
        });
        ChatPatterns chat = context.service(ChatPatterns.class);
        for (var pattern : List.of(FossilPatterns.DONE, FossilPatterns.EMPTY,
                NucleusProfitPatterns.REWARD, ChestPatterns.END)) {
            context.own(chat.on(context.featureId(), pattern, line -> {
                boolean header = pattern == FossilPatterns.DONE;
                if (pattern == FossilPatterns.EMPTY && !reader.open()) capture();
                reader.accept(line, clock.instant()).ifPresent(this::recordDig);
                // The previous block owns the previous trace. Freeze this one before the menu can close.
                if (header) capture();
            }));
        }
        context.scheduler().every(5, () -> {
            if (reader.open()) reader.expire(clock.instant()).ifPresent(this::recordDig);
        });
        refresh();
        context.own(context.service(Hud.class).add(HudWidget.builder("mining.fossil_profit").hiddenByDefault()
                .name("hud.mining.fossil_profit").show(Show.WHEN_ACTIVE).placement(Placement.below(Id.of("mining.nucleus_profit"), 4))
                .content(FossilProfit::content).activity(PROFIT, DIGS)
                .preview(PROFIT, 1_200_000L).preview(PROFIT_PER_HOUR, 3_100_000L).preview(DIGS, 12L)
                .preview(EMPTY_DIGS, 2L).preview(PROFIT_PER_DIG, 100_000L).preview(CHARGES, "14/18")
                .preview(CHARGES_AVG, 15.0).preview(SCRAP_USED, 12L).preview(SCRAP_FOUND, 9L)
                .preview(COST, 2_400_000L).preview(FINDS, 2L).preview(NAMES, "Helix, Tusk")
                .preview(DUST, 340L).preview(TOP, "Helix Fossil 1.5M").preview(BEST, 1_300_000L)
                .preview(LAST, "+120k · 14 charges").build()));
    }

    private void clearReaders() {
        reader = new FossilLoot();
        trace.clear();
        pending = Optional.empty();
        live();
    }

    private void capture() {
        pending = trace.finish();
        live();
    }

    private void live() {
        if (trace.digging()) chargesLeft.set(trace.left());
        else chargesLeft.clear();
        if (trace.digging() && trace.progress() != null) progress.set(trace.progress());
        else progress.clear();
    }

    private void found() {
        values.get(ScrapTracker.SCRAPS_SESSION).filter(n -> n > 0).ifPresentOrElse(scrapFound::set, scrapFound::clear);
    }

    private void visibility() {
        boolean hide = !settings.get(HUD) || settings.get(ONLY_CENTER)
                && !MiningPatterns.FOSSIL_CENTER.compiled().matcher(values.get(SkyblockValues.AREA).orElse("").strip()).matches();
        hidden.set(hide);
        show.set(!hide && session("excavations") > 0);
    }

    private void refresh() {
        clearReaders();
        last.clear();
        lastProfit.clear();
        charges.clear();
        found();
        publish();
    }

    private void recordDig(FossilLoot.Dig dig) {
        var entry = FossilLedger.quote(dig, pending, prices, new FossilLedger.Config(
                settings.get(SCRAP_PRICE), settings.get(DUST_VALUE), settings.get(POWDER_COINS)));
        pending = Optional.empty();
        entry.recordTo(tracker);
        log.add("Dig", entry.rewards().stream().map(r -> new CorpseLoot.Item(r.name(), r.count())).toList(),
                entry.profit(), !entry.partial(), entry.rewards().isEmpty() ? "" : entry.rewards().getFirst().name());
        long used = entry.usage().map(ChargeTrace.Usage::used).orElse(-1L);
        charges.set(entry.usage().map(u -> u.used() + "/" + u.max()).orElse("not seen"));
        String summary = entry.net() + (used < 0 ? "" : " · " + used + (used == 1 ? " charge" : " charges"));
        last.set(summary);
        lastProfit.set(entry.profit());
        publish();
        if (settings.get(CHAT)) alerts.chat("Excavation " + summary, entry.hover(settings.get(HOVER_MIN)));
        triggers.fire(Id.of("mining.fossil_profit_dig"), Map.of("profit", entry.profit(), "loot", entry.loot(),
                "cost", entry.scrapCost(), "charges", used, "fossils", entry.fossils(),
                "empty", dig.empty(), "partial", entry.partial()));
        for (var r : entry.rewards()) {
            boolean valuable = r.value() > settings.get(VALUABLE);
            if (r.fossil()) {
                triggers.fire(Id.of("mining.fossil_profit_fossil"), Map.of("fossil", r.name(), "count", r.count()));
                if (settings.get(FOSSIL_ALERT) && !(valuable && settings.get(VALUABLE_ALERT))) {
                    alerts.notice("CLAW_FOSSIL|minecraft:bone", r.name() + "!", 3);
                    alerts.sound(Alerts.Sound.PING);
                }
            }
            if (valuable) {
                triggers.fire(Id.of("mining.fossil_profit_valuable"),
                        Map.of("item", r.name(), "count", r.count(), "value", r.value()));
                if (settings.get(VALUABLE_ALERT)) {
                    alerts.notice("CLAW_FOSSIL|minecraft:bone", r.name() + "!", 3);
                    alerts.sound(Alerts.Sound.RARE);
                }
            }
        }
    }

    private long session(String key) { return Math.round(tracker.session(key)); }

    private void publish() {
        long count = session("excavations");
        digs.set(count);
        profit.set(session("coins"));
        profitPerHour.set(Math.round(tracker.perHour("coins")));
        if (count == 0) profitPerDig.clear();
        else profitPerDig.set(Math.round(tracker.session("coins") / count));
        emptyDigs.set(session("empty"));
        finds.set(session("fossils"));
        powder.set(session("powder"));
        dust.set(session("dust"));
        dustCoins.set(session("dust_coins"));
        cost.set(session("scrap_cost"));
        scrapUsed.set(session("scraps_used"));
        chargesUsed.set(session("charges_used"));
        if (session("charged_digs") == 0) chargesAvg.clear();
        else chargesAvg.set(tracker.session("charges_used") / session("charged_digs"));
        total.set(Math.round(tracker.total("coins")));
        digsTotal.set(Math.round(tracker.total("excavations")));
        tracker.label("best").flatMap(SavedNumbers::whole).ifPresentOrElse(best::set, best::clear);
        var counters = tracker.sessionCounters();
        names.set(counters.stream().filter(k -> k.startsWith("count.") && k.endsWith(" Fossil"))
                .map(k -> k.substring(6, k.length() - 7)).sorted().collect(Collectors.joining(", ")));
        unpriced.set(counters.stream().filter(k -> k.startsWith("unpriced.")).sorted()
                .map(k -> k.substring(9)).collect(Collectors.joining(", ")));
        top.set(counters.stream().filter(k -> k.startsWith("item."))
                .sorted(Comparator.comparingDouble(tracker::session).reversed().thenComparing(String::compareTo))
                .limit(3).map(k -> k.substring(5) + " " + compact(session(k))).collect(Collectors.joining(" · ")));
        visibility();
    }

    static Element content(ValueReader values) {
        long count = values.get(DIGS).orElse(0L);
        if (count == 0 || values.get(HIDDEN).orElse(false)) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        long net = values.get(PROFIT).orElse(0L);
        Tone tone = net > 0 ? Tone.SUCCESS : net < 0 ? Tone.DANGER : Tone.NEUTRAL;
        String missing = values.get(UNPRICED).orElse("");
        long hourly = values.get(PROFIT_PER_HOUR).orElse(0L);
        rows.add(Ui.row("Profit", Span.of(FossilLedger.amount(net, !missing.isBlank()), tone.text()),
                Span.of(Ui.perHour(hourly, compact(hourly)), ThemeTokens.HUD_LABEL)));
        rows.add(Ui.row("Digs", count + values.get(EMPTY_DIGS).filter(n -> n > 0).map(n -> " · " + n + " empty").orElse("")));
        rows.add(Ui.row("Avg dig", net == 0 && !missing.isBlank() ? CorpseLedger.UNKNOWN : signed(values.get(PROFIT_PER_DIG).orElse(0L))));
        rows.add(Ui.row("Charges", values.get(CHARGES_LEFT)
                .map(n -> n + " left" + values.get(PROGRESS).map(p -> " · " + Math.round(p) + "% dug").orElse(""))
                .orElseGet(() -> values.get(CHARGES).orElse("not seen")
                        + values.get(CHARGES_AVG).map(avg -> " · avg " + Math.round(avg)).orElse(""))));
        rows.add(Ui.row("Scrap", values.get(SCRAP_USED).orElse(count) + " used"
                + values.get(SCRAP_FOUND).map(n -> " · " + n + " found").orElse("")));
        boolean unpricedScrap = missing.contains("Suspicious Scrap");
        // Free scrap, or a profile that cannot buy any, has no cost to show.
        if (unpricedScrap || values.get(COST).filter(coins -> coins == 0).isEmpty()) {
            rows.add(Ui.row("Cost", signed(-values.get(COST).orElse(0L)) + (unpricedScrap ? ", some unknown" : "")));
        }
        rows.add(Ui.row("Fossils", values.get(FINDS).orElse(0L)
                + values.get(NAMES).filter(s -> !s.isBlank()).map(s -> " · " + s).orElse("")));
        rows.add(Ui.row("Fossil Essence", compact(values.get(DUST).orElse(0L))
                + values.get(DUST_COINS).filter(n -> n > 0).map(n -> " · " + compact(n) + " coins").orElse("")));
        values.get(TOP).ifPresent(s -> MiningTab.topRows(s, rows));
        values.get(LAST).ifPresent(s -> rows.add(Ui.row("Last dig", s)));
        values.get(BEST).ifPresent(n -> rows.add(Ui.row("Best dig", signed(n))));
        return Ui.card(Ui.header("Excavator"), rows);
    }
}
