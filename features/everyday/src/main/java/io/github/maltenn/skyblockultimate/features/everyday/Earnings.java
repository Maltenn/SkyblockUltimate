package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.TrackPeriod;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * What the money counters of the mod made today, this week, this month, under this mayor or in all, in one card and
 * with {@code /sbu earned}. The counters belong to their own features; this only adds them up. The purse stands apart,
 * as sold loot would otherwise count twice.
 */
@RegisterFeature(id = "everyday.earnings")
public final class Earnings implements Feature {
    static final String ID = "everyday.earnings";
    public static final Setting<String> PERIOD = Setting.choice("everyday.earnings.period", "today",
            "session", "today", "week", "month", "mayor", "total");

    /** One activity: a tracker, the counter with its coins and, where that is before costs, the counter to take off. */
    private record Source(String name, String tracker, String counter, String costs) {
        Source(String name, String tracker, String counter) {
            this(name, tracker, counter, null);
        }
    }

    /** Lists the player made in My profit are left out: they may follow the same drops as a counter here. */
    private static final List<Source> SOURCES = List.of(
            new Source("Slayer", "slayer", "profit"),
            new Source("Dragons", "dragon_profit", "profit"),
            new Source("Kuudra", "combat.kuudra_profit", "profit"),
            new Source("Ghosts", "ghosts", "profit"),
            new Source("Ender Nodes", "ender_nodes", "coins"),
            new Source("Fishing", "fishing_profit", "coins", "cost"),
            new Source("Pests", "garden_pest_profit", "profit"),
            new Source("Visitors", "garden_visitors", "profit"),
            new Source("Wood", "foraging_wood", "coins"),
            new Source("Tree Gifts", "foraging.tree_gifts", "coins"),
            new Source("Shards", "foraging_shards", "coins"),
            new Source("Gemstones", "mining_gem", "coins"),
            new Source("Treasure chests", "mining_chest_loot", "coins"),
            new Source("Corpses", "mining_corpse", "coins"),
            new Source("Fossils", "mining_fossil_profit", "coins"),
            new Source("Crystal Nucleus", "mining_nucleus_profit", "coins"),
            new Source("Dark Monoliths", "mining_monolith", "coins"),
            new Source("Bazaar flips", "items.bazaar_flip", "profit"),
            new Source("Experiments", "experiments", "loot", "costs"),
            new Source("Crops", "garden.income", "coins"),
            new Source("Diana", "diana_loot", "value"),
            new Source("Dungeon chests", "dungeon_chests", "profit"),
            new Source("Gifts", "everyday.gifts", "net"));

    record Row(String name, long coins) {}

    record Panel(TrackPeriod period, long sum, List<Row> rows, long purse, List<Row> past) {
        Element draw(boolean details) {
            if (rows.isEmpty() && purse == 0 && past.isEmpty()) return Element.EMPTY;
            var lines = new ArrayList<Element>();
            for (Row row : details ? rows : rows.subList(0, Math.min(3, rows.size()))) {
                lines.add(coins(row.name, row.coins));
            }
            if (purse != 0 && (details || rows.isEmpty())) lines.add(coins("Purse change", purse));
            if (details && !past.isEmpty()) {
                lines.add(Ui.line("Past days"));
                for (Row day : past) lines.add(coins(day.name, day.coins));
            }
            if (lines.isEmpty()) return Element.EMPTY;
            return Ui.card(rows.isEmpty() ? Ui.header(period.title())
                    : Ui.header(period.title(), Ui.value(Format.shortNumber(sum), sum < 0 ? Tone.DANGER : Tone.SUCCESS)), lines);
        }

        private static Element coins(String name, long amount) {
            return Ui.row(name, Format.shortNumber(amount), amount < 0 ? Tone.DANGER : Tone.NEUTRAL);
        }
    }

    static final ValueKey<Panel> CARD = ValueKey.of("earned.card", Panel.class);
    /** Written out: the widget editor lists the ids it finds in the source. */
    private static final Map<TrackPeriod, ValueKey<Long>> KEYS = new EnumMap<>(Map.of(
            TrackPeriod.SESSION, ValueKey.of("earned.session", Long.class),
            TrackPeriod.TODAY, ValueKey.of("earned.today", Long.class),
            TrackPeriod.WEEK, ValueKey.of("earned.week", Long.class),
            TrackPeriod.MONTH, ValueKey.of("earned.month", Long.class),
            TrackPeriod.MAYOR, ValueKey.of("earned.mayor", Long.class),
            TrackPeriod.TOTAL, ValueKey.of("earned.total", Long.class)));

    private static final ValueKey<Long> YESTERDAY = ValueKey.of("earned.yesterday", Long.class);
    private static final ValueKey<Long> AVERAGE = ValueKey.of("earned.day_average", Long.class);
    private static final ValueKey<Long> BEST = ValueKey.of("earned.best_day", Long.class);

    private final List<Tracker> trackers = new ArrayList<>();
    private final Map<TrackPeriod, ValuePublisher<Long>> sums = new EnumMap<>(TrackPeriod.class);
    private Tracker purse;
    private Tracker own;
    private InstantSource clock;
    private EarnedDays days;
    private ValuePublisher<Long> yesterday, average, best;
    private Settings settings;
    private ValuePublisher<Panel> card;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        settings = context.service(Settings.class);
        Trackers store = context.service(Trackers.class);
        own = store.tracker(context.featureId());
        clock = context.service(InstantSource.class);
        yesterday = context.own(values.publish(YESTERDAY));
        average = context.own(values.publish(AVERAGE));
        best = context.own(values.publish(BEST));
        trackers.clear();
        for (Source source : SOURCES) trackers.add(store.tracker(Id.of(source.tracker)));
        purse = store.tracker(CoinTracker.TRACKER);
        KEYS.forEach((period, key) -> sums.put(period, context.own(values.publish(key))));
        card = context.own(values.publish(CARD));
        context.scheduler().every(40, this::publish);
        context.own(settings.onChange(PERIOD, ignored -> publish()));
        for (Tracker tracker : trackers) context.own(tracker.onReset(this::publish));
        context.own(purse.onReset(this::publish));
        publish();
        context.own(context.service(ModCommands.class).add(context.featureId(), "earned", new ModCommands.Command() {
            @Override
            public String run(String input) {
                if (input.strip().equalsIgnoreCase("days")) return days.say(today());
                return say(input.isEmpty() ? shown() : TrackPeriod.of(input).orElseThrow(() ->
                        new IllegalArgumentException("Say which time, like /sbu earned week or days")));
            }

            @Override
            public List<String> suggest(String typed) {
                return Stream.concat(Stream.of(TrackPeriod.values()).map(TrackPeriod::id), Stream.of("days")).toList();
            }
        }));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("hud.everyday.earnings").hiddenByDefault()
                .placement(Placement.below(Id.of("everyday.coin_tracker"), 4))
                .content(v -> v.get(CARD).map(p -> p.draw(v.get(HudWidget.EXPANDED).orElse(false))).orElse(Element.EMPTY))
                .activity(KEYS.get(TrackPeriod.TOTAL))
                .preview(CARD, new Panel(TrackPeriod.TODAY, 18_400_000,
                        List.of(new Row("Slayer", 12_300_000), new Row("Fishing", 6_100_000)), 4_200_000,
                        List.of(new Row("Yesterday", 22_100_000), new Row("Dec 14", 9_800_000))))
                .onClick(() -> settings.set(PERIOD, shown().next().id())).build()));
    }

    private TrackPeriod shown() {
        return TrackPeriod.of(settings.get(PERIOD)).orElse(TrackPeriod.TODAY);
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ZoneId.systemDefault());
    }

    private void publish() {
        // The profile can have changed: its days are read again, which costs nothing while the text is the same.
        days = EarnedDays.read(days, own.label("days").orElse(""));
        sums.forEach((period, publisher) -> {
            Panel panel = read(period);
            publisher.set(panel.sum);
            if (period == TrackPeriod.TODAY && days.today(today(), panel.sum, panel.rows.isEmpty() ? "" : panel.rows.getFirst().name)) {
                own.setLabel("days", days.save());
            }
        });
        days.on(today().minusDays(1)).ifPresentOrElse(yesterday::set, yesterday::clear);
        days.average(today()).ifPresentOrElse(average::set, average::clear);
        days.best(today()).ifPresentOrElse(best::set, best::clear);
        card.set(read(shown()));
    }

    private Panel read(TrackPeriod period) {
        var rows = new ArrayList<Row>();
        long sum = 0;
        for (int i = 0; i < SOURCES.size(); i++) {
            Source source = SOURCES.get(i);
            Tracker tracker = trackers.get(i);
            double coins = tracker.amount(period, source.counter)
                    - (source.costs == null ? 0 : tracker.amount(period, source.costs));
            long rounded = Math.round(coins);
            if (rounded == 0) continue;
            rows.add(new Row(source.name, rounded));
            sum += rounded;
        }
        rows.sort(Comparator.comparingLong(Row::coins).reversed());
        return new Panel(period, sum, List.copyOf(rows), Math.round(purse.amount(period, CoinTracker.NET)),
                period == TrackPeriod.TODAY || period == TrackPeriod.WEEK ? days.past(today(), 7) : List.of());
    }

    private String say(TrackPeriod period) {
        Panel panel = read(period);
        String change = panel.purse == 0 ? "" : " · Purse change " + Format.shortNumber(panel.purse);
        if (panel.rows.isEmpty()) return period.title() + ": nothing counted" + change;
        var text = new StringBuilder(period.title()).append(": ").append(Format.shortNumber(panel.sum)).append(" coins");
        for (Row row : panel.rows) text.append(" · ").append(row.name).append(' ').append(Format.shortNumber(row.coins));
        return text.append(change).toString();
    }
}
