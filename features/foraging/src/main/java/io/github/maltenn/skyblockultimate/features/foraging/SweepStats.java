package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.StringJoiner;

@RegisterFeature(id = "foraging.sweep", islands = {"hub", "the_park", "foraging_1", "galatea", "torrhus_canyon",
        "garden", "private_island", "dynamic", "foraging_2", "foraging_3"})
public final class SweepStats implements Feature {
    private static final String ID = "foraging.sweep";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> AXE_ONLY = Setting.toggle(ID + ".axe_only", true);
    public static final Setting<Boolean> STYLE_ALERT = Setting.toggle(ID + ".style_alert", true);
    public static final Setting<Boolean> COMPACT_CHAT = Setting.toggle(ID + ".compact_chat", false);
    public static final Setting<Boolean> LOW_ALERT = Setting.toggle(ID + ".low_alert", false);

    /** Source: Skyblocker SweepOverlay.java; OBSERVED */
    static final TextPattern TAB = TextPattern.of("tab.foraging.sweep",
            "(?:.*?\\s)?Sweep:\\s*[∮\uE023]*\\s*(?<sweep>" + SweepBlock.NUMBER
                    + ")[∮\uE023]?(?:\\s+.*)?",
            "Sweep: \uE023142", "Sweep: ∮142", "Sweep: 142.5", "Sweep: ∮1,204");
    static final ValueKey<String> PERKS = ValueKey.of("foraging.hotf_perks", String.class);
    private record View(boolean enabled, boolean axeOnly, SweepSwing recent, String classic) {}

    public static final ValueKey<Double> SWEEP = ValueKey.of("foraging.sweep", Double.class);
    public static final ValueKey<Double> EXPECTED_FIG = ValueKey.of("foraging.sweep_expected_fig", Double.class);
    public static final ValueKey<Double> EXPECTED_MANGROVE = ValueKey.of("foraging.sweep_expected_mangrove", Double.class);
    public static final ValueKey<Double> EXPECTED_HELIX = ValueKey.of("foraging.sweep_expected_helix", Double.class);
    public static final ValueKey<Double> NEXT_FIG = ValueKey.of("foraging.sweep_next_fig", Double.class);
    public static final ValueKey<Double> NEXT_MANGROVE = ValueKey.of("foraging.sweep_next_mangrove", Double.class);
    public static final ValueKey<Double> NEXT_HELIX = ValueKey.of("foraging.sweep_next_helix", Double.class);
    public static final ValueKey<Double> TOUGHNESS = ValueKey.of("foraging.sweep_toughness", Double.class);
    public static final ValueKey<Double> LOGS = ValueKey.of("foraging.sweep_logs", Double.class);
    public static final ValueKey<Double> LOGS_BASE = ValueKey.of("foraging.sweep_logs_base", Double.class);
    public static final ValueKey<Double> LOGS_AVG = ValueKey.of("foraging.sweep_logs_avg", Double.class);
    public static final ValueKey<Double> LOGS_LOST = ValueKey.of("foraging.sweep_logs_lost", Double.class);
    public static final ValueKey<Double> BEST = ValueKey.of("foraging.sweep_best", Double.class);
    public static final ValueKey<String> SOURCE = ValueKey.of("foraging.sweep_source", String.class);
    public static final ValueKey<String> CURVE = ValueKey.of("foraging.sweep_curve", String.class);
    public static final ValueKey<String> TREE = ValueKey.of("foraging.sweep_tree", String.class);
    public static final ValueKey<String> PENALTY = ValueKey.of("foraging.sweep_penalty", String.class);
    public static final ValueKey<String> TIP = ValueKey.of("foraging.sweep_tip", String.class);
    public static final ValueKey<Long> HOTF = ValueKey.of("foraging.sweep_hotf", Long.class);
    public static final ValueKey<Long> HOTF_NEXT_COST = ValueKey.of("foraging.sweep_hotf_next_cost", Long.class);
    public static final ValueKey<Long> SWINGS = ValueKey.of("foraging.sweep_swings_session", Long.class);
    public static final ValueKey<Long> STYLE_MISSES = ValueKey.of("foraging.sweep_style_misses", Long.class);
    public static final ValueKey<Long> THROWS = ValueKey.of("foraging.sweep_throws", Long.class);
    public static final ValueKey<Long> CLEAN_PERCENT = ValueKey.of("foraging.sweep_clean_percent", Long.class);
    private static final ValueKey<View> VIEW = ValueKey.of("foraging.sweep_view", View.class);

    private ValuePublisher<Double> sweep;
    private ValuePublisher<Double> expectedFig;
    private ValuePublisher<Double> expectedMangrove;
    private ValuePublisher<Double> expectedHelix;
    private ValuePublisher<Double> nextFig;
    private ValuePublisher<Double> nextMangrove;
    private ValuePublisher<Double> nextHelix;
    private ValuePublisher<Double> toughness;
    private ValuePublisher<Double> logs;
    private ValuePublisher<Double> logsBase;
    private ValuePublisher<Double> logsAvg;
    private ValuePublisher<Double> logsLost;
    private ValuePublisher<Double> best;
    private ValuePublisher<String> source;
    private ValuePublisher<String> curve;
    private ValuePublisher<String> tree;
    private ValuePublisher<String> penalty;
    private ValuePublisher<String> tip;
    private ValuePublisher<Long> hotf;
    private ValuePublisher<Long> hotfNextCost;
    private ValuePublisher<Long> swingsSession;
    private long publishedSwings;
    private ValuePublisher<Long> styleMisses;
    private ValuePublisher<Long> throwsCount;
    private ValuePublisher<Long> cleanPercent;
    private ValuePublisher<View> view;

    private Values values;
    private Settings settings;
    private Tracker tracker;
    private InstantSource clock;
    private Triggers triggers;
    private Alerts alerts;
    private String matched;
    private SweepBlock block = new SweepBlock();
    private SweepCurve model = new SweepCurve();
    private final Set<String> warned = new HashSet<>();
    private final Map<String, Double> pending = new HashMap<>();
    private String profile;
    private String perkLabel;
    private SweepSwing recent;
    private String classic = "";
    /** What the published estimates were worked out from, or null. */
    private SweepCurve forecast;
    private int forecastRevision;
    private double forecastSweep;
    private long changedAt = -5000;
    private long alertedAt = -3000;
    private long detailsAt = -3000;
    private double detailsReading;
    private boolean newerTab;
    private double tabReading;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(Id.of("foraging_sweep"));
        var state = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        sweep = context.own(values.publish(SWEEP));
        expectedFig = context.own(values.publish(EXPECTED_FIG));
        expectedMangrove = context.own(values.publish(EXPECTED_MANGROVE));
        expectedHelix = context.own(values.publish(EXPECTED_HELIX));
        nextFig = context.own(values.publish(NEXT_FIG));
        nextMangrove = context.own(values.publish(NEXT_MANGROVE));
        nextHelix = context.own(values.publish(NEXT_HELIX));
        toughness = context.own(values.publish(TOUGHNESS));
        logs = context.own(values.publish(LOGS));
        logsBase = context.own(values.publish(LOGS_BASE));
        logsAvg = context.own(values.publish(LOGS_AVG));
        logsLost = context.own(values.publish(LOGS_LOST));
        best = context.own(values.publish(BEST));
        source = context.own(values.publish(SOURCE));
        curve = context.own(values.publish(CURVE));
        tree = context.own(values.publish(TREE));
        penalty = context.own(values.publish(PENALTY));
        tip = context.own(values.publish(TIP));
        hotf = context.own(values.publish(HOTF));
        hotfNextCost = context.own(values.publish(HOTF_NEXT_COST));
        swingsSession = context.own(values.publish(SWINGS));
        styleMisses = context.own(values.publish(STYLE_MISSES));
        throwsCount = context.own(values.publish(THROWS));
        cleanPercent = context.own(values.publish(CLEAN_PERCENT));
        view = context.own(values.publish(VIEW));
        context.own(context.service(Hud.class).add(widget()));
        context.own(settings.onChange(HUD, ignored -> refresh()));
        context.own(settings.onChange(AXE_ONLY, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> travel()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, this::profile));
        context.own(values.observe(PERKS, ignored -> perk()));
        context.own(values.observe(TreeProgress.TYPE, type -> type.ifPresent(this::checkLow)));
        context.on(MenuChanged.class, event -> event.menu()
                .filter(menu -> menu.type().equals("heart_of_the_forest"))
                .flatMap(menu -> menu.items().stream()
                        .filter(item -> ForagingPatterns.SWEEP.compiled().matcher(item.name()).matches())
                        .findFirst()).ifPresent(item -> {
                    if (publishedLevel().isEmpty()) {
                        SweepPerk.menu(item.lore()).ifPresent(this::remember);
                    }
                }));
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equals("Stats")) event.widget().ifPresent(this::tab);
        });
        var chat = context.service(ChatPatterns.class);
        for (var pattern : SweepBlock.CHAT) {
            context.own(chat.on(context.featureId(), pattern, match -> {
                matched = match.text();
                block.accept(match, clock.millis()).ifPresent(this::finish);
                if (pattern == SweepBlock.HEADER) newerTab = false;
            }));
        }
        // ChatReceived follows pattern dispatch and also sees unrelated lines.
        context.on(ChatReceived.class, event -> {
            if (!event.text().equals(matched)) block.unrelated(clock.millis()).ifPresent(this::finish);
            matched = null;
        });
        context.own(context.service(ChatFilter.class).add(context.featureId(), ChatFilter.Filter.named(
                ChatFilter.Kind.of("Sweep details", settings, COMPACT_CHAT), line ->
                settings.get(COMPACT_CHAT) && matches(line) ? ChatFilter.Decision.HIDE : ChatFilter.Decision.KEEP)));
        context.scheduler().every(1, () -> {
            long now = clock.millis();
            var expired = block.expire(now);
            if (expired.isPresent()) finish(expired.get());
            if (recent != null && now - recent.at() >= 10_000) {
                recent = null;
                refresh();
            }
            if (count("swings") != publishedSwings) session();
        });
        travel();
        profile(values.get(SkyblockValues.PROFILE_ID));
        state.tabList().widget("Stats").ifPresent(this::tab);
    }

    private boolean matches(String text) {
        for (var pattern : SweepBlock.CHAT) {
            if (pattern.compiled().matcher(text).matches()) return true;
        }
        return false;
    }

    private void travel() {
        block = new SweepBlock();
        warned.clear();
        recent = null;
        tree.clear();
        toughness.clear();
        logs.clear();
        logsBase.clear();
        penalty.clear();
        tip.clear();
        refresh();
    }

    private void refresh() {
        view.set(new View(settings.get(HUD), settings.get(AXE_ONLY), recent, classic));
    }

    private void profile(Optional<String> id) {
        if (profile != null && !id.equals(Optional.of(profile))) {
            travel();
            sweep.clear();
            source.clear();
            best.clear();
            model = new SweepCurve();
            perkLabel = null;
            changedAt = -5000;
            detailsAt = -3000;
            forecast();
        }
        profile = id.orElse(null);
        if (profile != null) {
            pending.forEach(tracker::add);
            pending.clear();
            String early = model.saved();
            model = new SweepCurve();
            tracker.label("curve").ifPresent(model::restore);
            model.restore(early);
            if (!early.isEmpty()) tracker.setLabel("curve", model.saved());
            tracker.label("best").ifPresent(text -> {
                try {
                    best.set(Math.max(values.get(BEST).orElse(0.0), SweepBlock.number(text)));
                } catch (NumberFormatException ignored) {
                    // Replace a damaged label on the next reading.
                }
            });
            values.get(BEST).ifPresent(value -> tracker.setLabel("best", value.toString()));
            if (perkLabel == null) perkLabel = tracker.label("perk").orElse(null);
            else tracker.setLabel("perk", perkLabel);
        }
        perk();
        forecast();
        session();
    }

    private Optional<SweepPerk.Rank> publishedLevel() {
        return values.get(PERKS).flatMap(SweepPerk::published);
    }

    private void perk() {
        var published = publishedLevel();
        if (published.isPresent()) remember(published.get());
        else {
            hotf.clear();
            hotfNextCost.clear();
            if (perkLabel != null) {
                try {
                    String[] parts = perkLabel.split(":", 3);
                    if (parts.length == 3) showLevel(new SweepPerk.Rank(
                            Integer.parseInt(parts[0]), Integer.parseInt(parts[1])));
                } catch (NumberFormatException ignored) {
                    // Unknown until the next menu visit.
                }
            }
        }
    }

    private void remember(SweepPerk.Rank rank) {
        perkLabel = rank.level() + ":" + rank.cap() + ":" + clock.millis();
        if (profile != null) tracker.setLabel("perk", perkLabel);
        showLevel(rank);
    }

    private void showLevel(SweepPerk.Rank rank) {
        hotf.set((long) rank.level());
        SweepPerk.nextCost(rank.level(), rank.cap()).ifPresentOrElse(cost -> hotfNextCost.set((long) cost), hotfNextCost::clear);
    }

    private void tab(TabWidget widget) {
        read(widget).ifPresent(sweep -> {
            tabReading = sweep;
            if (clock.millis() - detailsAt > 2000 || Math.abs(tabReading - detailsReading) > 1) {
                newerTab = true;
                reading(tabReading, "tab");
            }
        });
    }

    /** The Sweep in the Stats part of the tab list. */
    static Optional<Double> read(TabWidget widget) {
        for (String line : widget.lines()) {
            var match = TAB.compiled().matcher(line);
            if (!match.matches()) continue;
            try {
                return Optional.of(SweepBlock.number(match.group("sweep")));
            } catch (NumberFormatException ignored) {
                // Another line may be whole.
            }
        }
        return Optional.empty();
    }

    private void reading(double amount, String from) {
        var previous = values.get(SWEEP);
        sweep.set(amount);
        source.set(from);
        recordBest(amount);
        publishReading(amount, previous);
    }

    private void recordBest(double amount) {
        if (amount > values.get(BEST).orElse(-1.0)) {
            best.set(amount);
            if (profile != null) tracker.setLabel("best", Double.toString(amount));
        }
    }

    private void publishReading(double amount, Optional<Double> previous) {
        forecast();
        long now = clock.millis();
        if (previous.isPresent() && Math.abs(previous.get() - amount) >= 1 && now - changedAt >= 5000) {
            changedAt = now;
            triggers.fire(Id.of(ID + "_changed"), Map.of("sweep", amount, "previous", previous.get()));
        }
        values.get(TreeProgress.TYPE).or(() -> values.get(TREE)).ifPresent(this::checkLow);
    }

    private void forecast() {
        var current = values.get(SWEEP);
        if (current.isPresent() && forecast == model && forecastRevision == model.revision()
                && forecastSweep == current.get()) {
            // The estimates depend on nothing else, and only the branch below clears them.
            refresh();
            return;
        }
        forecast = current.isPresent() ? model : null;
        forecastRevision = model.revision();
        forecastSweep = current.orElse(0.0);
        classic = "";
        if (current.isEmpty()) {
            expectedFig.clear();
            expectedMangrove.clear();
            expectedHelix.clear();
            nextFig.clear();
            nextMangrove.clear();
            nextHelix.clear();
            curve.clear();
        } else {
            double amount = current.get();
            var lines = new StringJoiner("\n");
            var woods = new StringJoiner(" · ");
            for (var wood : Woods.ALL) {
                String type = wood.type();
                var estimate = model.estimate(type, amount);
                lines.add(type + ": " + estimate.confidence() + (estimate.mismatch() > 0
                        ? " mismatch " + String.format(Locale.ROOT, "%.2f", estimate.mismatch()) : ""));
                switch (type) {
                    case "fig" -> set(expectedFig, estimate.logs());
                    case "mangrove" -> set(expectedMangrove, estimate.logs());
                    case "helix" -> set(expectedHelix, estimate.logs());
                    default -> {
                        if (estimate.mismatch() > 0) woods.add(wood.name() + " " + fmt(estimate.logs().orElseThrow()));
                    }
                }
            }
            classic = "Other trees about " + fmt(Math.min(35, amount)) + (woods.length() == 0 ? "" : " · " + woods);
            set(nextFig, SweepCurve.nextLog("fig", amount));
            set(nextMangrove, SweepCurve.nextLog("mangrove", amount));
            set(nextHelix, SweepCurve.nextLog("helix", amount));
            curve.set(lines.toString());
        }
        refresh();
    }

    private static void set(ValuePublisher<Double> output, OptionalDouble value) {
        value.ifPresentOrElse(output::set, output::clear);
    }

    private void checkLow(String type) {
        var amount = values.get(SWEEP);
        if (amount.isEmpty() || warned.contains(type)) return;
        var estimate = model.estimate(type, amount.get());
        if (estimate.logs().orElse(1) >= 1) return;
        var needed = SweepCurve.threshold(type, 1);
        warned.add(type);
        triggers.fire(Id.of(ID + "_too_low"), Map.of("tree", type, "sweep", amount.get(),
                "needed", needed.isPresent() ? needed.getAsDouble() : "?"));
        if (settings.get(LOW_ALERT)) alerts.chat(name(type) + " needs more Sweep"
                + (needed.isPresent() ? " · about " + fmt(needed.getAsDouble()) + " for one log" : ""));
    }

    private void finish(SweepSwing swing) {
        recent = swing;
        tree.set(swing.tree());
        Optional.ofNullable(swing.toughness()).ifPresentOrElse(toughness::set, toughness::clear);
        Optional.ofNullable(swing.logs()).ifPresentOrElse(logs::set, logs::clear);
        Optional.ofNullable(swing.baseLogs()).ifPresentOrElse(logsBase::set, logsBase::clear);
        penalty.set(swing.penalty());
        tip.set(swing.tip());
        if (swing.baseLogs() != null && !SweepCurve.branch(swing.tree(), swing.toughness())) {
            if (model.observe(swing.tree(), swing.sweep(), swing.baseLogs()) && profile != null) tracker.setLabel("curve", model.saved());
        }
        add("swings", 1);
        add("swings_" + swing.tree(), 1);
        if (swing.logs() != null) {
            add("measured", 1);
            add("logs", swing.logs());
            add("logs_" + swing.tree(), swing.logs());
            add("lost", swing.lost());
            if (swing.clean()) add("clean", 1);
        }
        if (swing.wrongStyle()) add("style", 1);
        if (swing.thrown()) add("throws", 1);
        session();
        detailsAt = swing.at();
        detailsReading = swing.sweep();
        if (newerTab && Math.abs(tabReading - swing.sweep()) > 1) {
            recordBest(swing.sweep());
            forecast();
        } else {
            reading(swing.sweep(), "details");
        }
        checkLow(swing.tree());
        triggers.fire(Id.of(ID + "_swing"), Map.of("tree", swing.tree(), "sweep", swing.sweep(),
                "logs", swing.logs() == null ? "?" : swing.logs(), "penalty", swing.penalty()));
        if (swing.wrongStyle()) {
            triggers.fire(Id.of(ID + "_wrong_style"), Map.of("tree", swing.tree(), "tip", swing.tip(),
                    "lost", swing.lost()));
            if (settings.get(STYLE_ALERT) && clock.millis() - alertedAt >= 3000) {
                alertedAt = clock.millis();
                alerts.line("Wrong style" + (swing.tip().isEmpty() ? "" : ": " + swing.tip()), 2);
            }
        }
        if (settings.get(COMPACT_CHAT)) {
            String text = "Sweep " + fmt(swing.sweep());
            if (swing.logs() != null) text += " · " + name(swing.tree()) + " " + fmt(swing.logs()) + " logs";
            for (var p : swing.penalties()) text += " · " + label(p).toLowerCase(Locale.ROOT);
            if (!swing.tip().isEmpty()) text += " (" + swing.tip() + ")";
            alerts.chat(text);
        }
    }

    // The tracker still targets the previous profile until the next ID arrives.
    private void add(String key, double amount) {
        if (profile == null) pending.merge(key, amount, Double::sum);
        else tracker.add(key, amount);
    }

    private double count(String key) {
        if (profile != null) return tracker.session(key);
        Double amount = pending.get(key);
        return amount == null ? 0 : amount;
    }

    private void session() {
        publishedSwings = (long) count("swings");
        swingsSession.set(publishedSwings);
        throwsCount.set((long) count("throws"));
        styleMisses.set((long) count("style"));
        logsLost.set(count("lost"));
        double measured = count("measured");
        if (measured >= 5) cleanPercent.set(Math.round(100 * count("clean") / measured));
        else cleanPercent.clear();
        if (measured > 0) logsAvg.set(count("logs") / measured);
        else logsAvg.clear();
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.1f", value).replaceFirst("\\.0$", "");
    }

    private static String name(String type) {
        return Character.toUpperCase(type.charAt(0)) + type.substring(1).replace('_', ' ');
    }

    private static String label(SweepSwing.Penalty p) {
        String reason = switch (p.reason()) {
            case "style" -> "Wrong style";
            case "throw" -> "Throw";
            default -> p.reason();
        };
        return reason + " −" + fmt(Math.abs(p.percent())) + "%";
    }

    private static boolean axe(ValueReader r) {
        return r.get(SkyblockValues.HELD_ITEM).filter(item -> "AXE".equals(item.type())).isPresent();
    }

    private static HudWidget widget() {
        var sample = new SweepSwing(142.5, "fig", 7.0, 12.8, 6.4,
                List.of(new SweepSwing.Penalty("style", -50, 6.4)), "Cut the trunk first", 0);
        return HudWidget.builder(ID).hiddenByDefault().name("Sweep").placement(Placement.below(Id.of("foraging.hotf"), 4))
                .show(Show.WHEN_ACTIVE).activity(SWEEP, LOGS, SWINGS)
                .happening(r -> r.get(VIEW).filter(v -> v.enabled() && (v.recent() != null
                        || (axe(r) && r.get(SWEEP).isPresent()))).isPresent())
                .content(SweepStats::content).preview(VIEW, new View(true, true, sample, "Other trees about 35"))
                .preview(SWEEP, 142.5).preview(TREE, "fig").preview(TOUGHNESS, 7.0)
                .preview(LOGS_BASE, 12.8).preview(LOGS, 6.4).preview(PENALTY, "style").preview(TIP, sample.tip())
                .preview(EXPECTED_FIG, 12.8).preview(EXPECTED_MANGROVE, 6.9).preview(NEXT_FIG, 151.2)
                .preview(HOTF, 13L).preview(HOTF_NEXT_COST, 3375L).preview(SWINGS, 214L)
                .preview(SkyblockValues.HELD_ITEM, new SkyblockItem("AXE", Optional.empty(), "Axe", List.of(),
                        1, Optional.empty(), "AXE", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(),
                        List.of(), Optional.empty(), Map.of()))
                .preview(Lottery.SHOW, true).preview(Lottery.HERE, true).preview(Lottery.STATE, "active")
                .preview(Lottery.LABEL, "+50 Fig Fortune").preview(Lottery.LEFT, 742L)
                .preview(CLEAN_PERCENT, 92L).preview(LOGS_LOST, 38.4).build();
    }

    static Element content(ValueReader r) {
        View card = r.get(VIEW).orElse(new View(true, false, null, ""));
        if (!card.enabled()) return Element.EMPTY;
        if (r.get(SWEEP).isEmpty()) return Ui.card(Ui.hint("Turn on Sweep under Stats in /tab"));
        if (card.axeOnly() && card.recent() == null && !axe(r)) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        double amount = r.get(SWEEP).orElseThrow();
        // The last swing comes first: a closed card shows two lines.
        lastSwing(card.recent(), rows);
        if (r.get(Lottery.SHOW).orElse(false) && axe(r)) {
            if (r.get(Lottery.STATE).orElse("").equals("stale")) {
                rows.add(Ui.row("Lottery", "New day, open /hotf", Tone.NEUTRAL));
            } else {
                r.get(Lottery.LABEL).ifPresent(label -> r.get(Lottery.LEFT).ifPresent(seconds -> {
                    String time = SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
                    rows.add(Ui.row("Lottery", label + " · " + time + " left",
                            r.get(Lottery.HERE).orElse(false) ? Tone.SUCCESS : Tone.NEUTRAL));
                }));
            }
        }
        String confidence = r.get(CURVE).orElse("");
        var expected = new StringJoiner(" · ");
        r.get(EXPECTED_FIG).ifPresent(n -> expected.add("Fig " + mark(confidence, "fig") + fmt(n)));
        r.get(EXPECTED_MANGROVE).ifPresent(n -> expected.add("Mangrove " + mark(confidence, "mangrove") + fmt(n)));
        // Out of reach at first: no "0" beside every Galatea reading.
        r.get(EXPECTED_HELIX).filter(n -> n > 0).ifPresent(n -> expected.add("Helix " + mark(confidence, "helix") + fmt(n)));
        rows.addAll(Ui.rowLines("Logs per swing", expected.toString(), confidence.contains("mismatch") ? Tone.WARNING : Tone.NEUTRAL));
        if (!card.classic().isEmpty()) rows.add(Ui.row("Other trees", card.classic().substring("Other trees ".length())));
        String type = r.get(TreeProgress.TYPE).or(() -> r.get(TREE)).orElse("fig");
        if (Set.of("fig", "mangrove", "helix").contains(type)) {
            SweepCurve.nextLog(type, amount).ifPresent(next -> {
                double previous = SweepCurve.threshold(type, SweepCurve.expected(type, amount).orElseThrow()).orElseThrow();
                rows.add(Ui.row("Next log at", mark(confidence, type) + fmt(next) + " Sweep", Tone.NEUTRAL));
                rows.add(Ui.meter((float) ((amount - previous) / (next - previous))));
            });
        }
        r.get(HOTF).ifPresent(level -> rows.add(Ui.row("Heart of the Forest", "+" + level + " Sweep")));
        r.get(HOTF_NEXT_COST).ifPresent(cost -> rows.add(Ui.row("Next +1 Sweep",
                "about " + (cost >= 1000 ? fmt(cost / 1000.0) + "k" : cost) + " Whispers")));
        rows.add(Ui.row("Swings", r.get(SWINGS).orElse(0L) + r.get(CLEAN_PERCENT)
                .map(n -> " · " + n + "% without a penalty").orElse(""), Tone.NEUTRAL));
        r.get(LOGS_LOST).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row("Lost this session", fmt(n) + " logs")));
        return Ui.card(Ui.header("Sweep", Ui.value(fmt(amount))), rows);
    }

    private static void lastSwing(SweepSwing last, List<Element> rows) {
        if (last == null || last.logs() == null) return;
        String base = last.baseLogs() == null ? "" : "/" + fmt(last.baseLogs());
        rows.add(Ui.row(name(last.tree()), fmt(last.logs()) + base + " logs",
                last.wrongStyle() ? Tone.DANGER : last.clean() ? Tone.NEUTRAL : Tone.WARNING));
        for (var p : last.penalties()) {
            String text = label(p);
            int amount = text.lastIndexOf(' ');
            rows.add(Ui.row(text.substring(0, amount), text.substring(amount + 1),
                    p.reason().equals("style") ? Tone.DANGER : Tone.WARNING));
        }
        if (!last.tip().isEmpty()) rows.add(Ui.hint(last.tip()));
    }

    private static String mark(String confidence, String type) {
        return confidence.contains(type + ": documented") ? "about " : "";
    }
}
