package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.TrackPeriod;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPages;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.time.DayOfWeek;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What the money counters of the mod made today, this week, this month, under this mayor or in all, in one card and
 * with {@code /sbu earned}. The counters belong to their own features; this only adds them up. The purse stands apart,
 * as sold loot would otherwise count twice.
 *
 * <p>{@code /sbu earned} alone opens {@link PayPage}: what an hour of each activity brought, timed by {@link PayClock},
 * and how many hours a goal is away.
 */
@RegisterFeature(id = "everyday.earnings")
public final class Earnings implements Feature {
    static final String ID = "everyday.earnings";
    public static final Setting<String> PERIOD = Setting.choice("everyday.earnings.period", "today",
            "session", "today", "week", "month", "mayor", "total");

    /** One activity: a tracker, the counter with its coins and, where that is before costs, the counter to take off. */
    record Source(String name, String tracker, String counter, String costs) {
        Source(String name, String tracker, String counter) {
            this(name, tracker, counter, null);
        }
    }

    /** Lists the player made in My profit are left out: they may follow the same drops as a counter here. */
    static final List<Source> SOURCES = List.of(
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

    /** Coins that belong to no hour of play, with the reason. */
    static final Map<String, PayPage.Aside> ASIDE = Map.of(
            "Bazaar flips", new PayPage.Aside("Bazaar flips", "minecraft:gold_ingot", 0, "Orders fill while you do something else"),
            "Experiments", new PayPage.Aside("Experiments", "minecraft:enchanting_table", 0, "Only a few a day"),
            "Gifts", new PayPage.Aside("Gifts", "minecraft:red_bundle", 0, "Only while there are gifts to give"),
            "Dark Monoliths", new PayPage.Aside("Dark Monoliths", "minecraft:dragon_egg", 0, "Found on the way"));
    private static final int COMPARE_TICKS = 600, SAVE_TICKS = 1200;
    /** What the goal counts with: long enough to be steady, short enough to be the gear of today. */
    private static final int RATE_DAYS = 30;

    record Row(String name, long coins) {}

    record Panel(TrackPeriod period, long sum, List<Row> rows, long purse, List<Row> past, String pays) {
        Panel pays(String best) {
            return new Panel(period, sum, rows, purse, past, best);
        }

        Element draw(boolean details) {
            if (rows.isEmpty() && purse == 0 && past.isEmpty()) return Element.EMPTY;
            var lines = new ArrayList<Element>();
            for (Row row : details ? rows : rows.subList(0, Math.min(3, rows.size()))) {
                lines.add(coins(row.name, row.coins));
            }
            if (purse != 0 && (details || rows.isEmpty())) lines.add(coins("Purse change", purse));
            if (details && !pays.isEmpty()) lines.add(Ui.row("Pays best", pays));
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

    private static final ValueKey<String> PAYS_BEST = ValueKey.of("earned.pays_best", String.class);
    private static final ValueKey<Long> PAYS_RATE = ValueKey.of("earned.pays_best_rate", Long.class);
    private static final ValueKey<Long> GOAL_LEFT = ValueKey.of("earned.goal_left", Long.class);

    private static final Kept<PayClock.Memory> TIMED = new Kept<>(PayClock.Memory::new);

    private Values values;
    private Prices prices;
    private RankedPages pages;
    private PayClock pay;
    private PayClock.Memory memory;
    private boolean unsaved;
    private String cardPays = "";
    private ValuePublisher<String> paysBest;
    private ValuePublisher<Long> paysRate, goalLeft;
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
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        pages = context.service(RankedPages.class);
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
        paysBest = context.own(values.publish(PAYS_BEST));
        paysRate = context.own(values.publish(PAYS_RATE));
        goalLeft = context.own(values.publish(GOAL_LEFT));
        TIMED.open(context);
        pay = new PayClock(store, values, context.service(PlayerPosition.class));
        context.on(BlockMined.class, ignored -> pay.mined());
        context.scheduler().every(40, () -> {
            time();
            publish();
        });
        context.scheduler().every(COMPARE_TICKS, this::compare);
        context.scheduler().every(SAVE_TICKS, this::saveTimes);
        context.own((Subscription) this::saveTimes);
        context.own(settings.onChange(PERIOD, ignored -> {
            compare();
            publish();
        }));
        for (int i = 0; i < SOURCES.size(); i++) {
            String name = SOURCES.get(i).tracker;
            context.own(trackers.get(i).onReset(() -> {
                if (memory != null) PayActivity.with(name).forEach(memory.session::remove);
                publish();
            }));
        }
        context.own(purse.onReset(this::publish));
        publish();
        context.own(context.service(ModCommands.class).add(context.featureId(), "earned", new ModCommands.Command() {
            @Override
            public String run(String input) {
                String typed = input.strip();
                if (typed.isEmpty()) return open();
                if (typed.equalsIgnoreCase("days")) return days.say(today());
                String[] words = typed.split("\\s+", 2);
                if (words[0].equalsIgnoreCase("goal")) return goal(words.length > 1 ? words[1] : "");
                return say(TrackPeriod.of(typed).orElseThrow(() ->
                        new IllegalArgumentException("Say which time, like /sbu earned week or days")));
            }

            @Override
            public List<String> suggest(String typed) {
                if (typed.regionMatches(true, 0, "goal ", 0, 5)) {
                    String item = typed.substring(5);
                    return item.length() < 2 ? List.of("goal off", "goal 500m") : prices.itemNames().values().stream()
                            .filter(name -> name.regionMatches(true, 0, item, 0, item.length())).distinct().limit(20)
                            .map(name -> "goal " + name).toList();
                }
                return Stream.concat(Stream.of(TrackPeriod.values()).map(TrackPeriod::id), Stream.of("days", "goal ")).toList();
            }
        }));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("hud.everyday.earnings").hiddenByDefault()
                .placement(Placement.below(Id.of("everyday.coin_tracker"), 4))
                .content(v -> v.get(CARD).map(p -> p.draw(v.get(HudWidget.EXPANDED).orElse(false))).orElse(Element.EMPTY))
                .activity(KEYS.get(TrackPeriod.TOTAL))
                .preview(CARD, new Panel(TrackPeriod.TODAY, 18_400_000,
                        List.of(new Row("Slayer", 12_300_000), new Row("Fishing", 6_100_000)), 4_200_000,
                        List.of(new Row("Yesterday", 22_100_000), new Row("Dec 14", 9_800_000)), "Slayer, 14M/h"))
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
        card.set(read(shown()).pays(cardPays));
    }

    /** What comes from all the days together changes slowly, and goes through every one of them. */
    private void compare() {
        cardPays = pays(shown(), 1);
        var month = month();
        PayRate.ranked(month).stream().findFirst().ifPresentOrElse(best -> {
            paysBest.set(best.title);
            paysRate.set(Math.round(month.get(best).perHour()));
        }, () -> {
            paysBest.clear();
            paysRate.clear();
        });
        var goal = goal();
        if (goal == null || goal.price().isEmpty()) goalLeft.clear();
        else goalLeft.set(Math.round(goal.left()));
    }

    /** Without the profile's id the counters can still be the last profile's. */
    private void time() {
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) {
            memory = null;
            return;
        }
        memory = memory();
        unsaved |= pay.look(memory, clock.instant());
    }

    private PayClock.Memory memory() {
        var kept = TIMED.of(values);
        String saved = own.label("paid").orElse("");
        if (kept.days == null || !saved.equals(kept.saved)) {
            kept.days = PayDays.read(saved);
            kept.saved = saved;
        }
        return kept;
    }

    private void saveTimes() {
        // Another profile can be in since the last look: its file is not for these days.
        if (!unsaved || memory == null || memory != TIMED.of(values)) return;
        unsaved = false;
        memory.saved = memory.days.save();
        own.setLabel("paid", memory.saved);
    }

    private Map<PayActivity, PayRate> month() {
        var first = today().minusDays(RATE_DAYS - 1);
        return memory == null ? Map.of() : memory.days.rates(day -> !day.date().isBefore(first));
    }

    /** The first day of a period, null where it has none. */
    private LocalDate first(TrackPeriod period) {
        LocalDate today = today();
        return switch (period) {
            case SESSION, TOTAL -> null;
            case TODAY -> today;
            case WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> today.withDayOfMonth(1);
            case MAYOR -> LocalDate.ofInstant(Election.Term.at(clock.instant()).start(), ZoneId.systemDefault());
        };
    }

    private Map<PayActivity, PayRate> rates(TrackPeriod period) {
        if (memory == null) return Map.of();
        if (period == TrackPeriod.SESSION) return PayDays.rates(memory.session, Map.of());
        var first = first(period);
        int term = Election.Term.at(clock.instant()).year();
        Predicate<PayDays.Day> in = period == TrackPeriod.MAYOR ? day -> day.term() == term
                : first == null ? day -> true : day -> !day.date().isBefore(first);
        return memory.days.rates(in);
    }

    private PayGoal.State goal() {
        var goal = own.label("goal").map(PayGoal::read).orElse(null);
        return goal == null ? null : goal.state(prices, values);
    }

    private String goal(String typed) {
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) {
            throw new IllegalArgumentException("Your SkyBlock profile is not known yet. Try again in a moment.");
        }
        if (typed.equalsIgnoreCase("off")) {
            boolean had = own.label("goal").isPresent();
            own.removeLabel("goal");
            compare();
            return had ? "Goal removed" : "There is no goal";
        }
        if (!typed.isBlank()) own.setLabel("goal", PayGoal.parse(typed, prices, values).save());
        compare();
        var state = goal();
        if (state == null) throw new IllegalArgumentException("No goal yet. Try /sbu earned goal 500m, or the name of an item");
        return PayGoal.say(state, month());
    }

    private String open() {
        // Without a window, the text says the sums at least.
        return pages.open(new PayPage(this::facts, shown(), () -> goal("off"))) ? "" : say(shown());
    }

    private PayPage.Facts facts(TrackPeriod period) {
        Panel panel = read(period);
        // Their sums in all go back further than the 60 days of that tab.
        var asides = panel.rows.stream().filter(row -> period != TrackPeriod.TOTAL && ASIDE.containsKey(row.name)).map(row -> {
            var aside = ASIDE.get(row.name);
            return new PayPage.Aside(aside.name(), aside.icon(), row.coins, aside.why());
        }).toList();
        LocalDate since = memory == null ? null : memory.days.since(), first = first(period);
        if (first != null && since != null && !since.isAfter(first)) since = null;
        return new PayPage.Facts(period, panel.sum, rates(period), asides, period == TrackPeriod.SESSION ? null : since, goal(),
                month(), prices.valuation() == Valuation.NPC);
    }

    /** {@code Slayer, 14M/h}, empty while nothing can be compared. */
    private String pays(TrackPeriod period, int most) {
        var rates = rates(period);
        return PayRate.ranked(rates).stream().limit(most)
                .map(activity -> activity.title + ", " + Format.shortNumber(rates.get(activity).perHour()) + "/h")
                .collect(Collectors.joining(" · "));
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
                period == TrackPeriod.TODAY || period == TrackPeriod.WEEK ? days.past(today(), 7) : List.of(), "");
    }

    private String say(TrackPeriod period) {
        Panel panel = read(period);
        String change = panel.purse == 0 ? "" : " · Purse change " + Format.shortNumber(panel.purse);
        if (panel.rows.isEmpty()) return period.title() + ": nothing counted" + change;
        var text = new StringBuilder(period.title()).append(": ").append(Format.shortNumber(panel.sum)).append(" coins");
        for (Row row : panel.rows) text.append(" · ").append(row.name).append(' ').append(Format.shortNumber(row.coins));
        String pays = pays(period, 3);
        return text.append(change).append(pays.isEmpty() ? "" : " · Pays best: " + pays).toString();
    }
}
