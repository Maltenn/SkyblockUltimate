package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.api.skyblock.ServerHeartbeat;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Run statistics (roadmap area 10, feature 9): when Hypixel prints the end-of-run
 * {@code Team Score: 287 (S)} line, counts the run for its floor (runs, S+ runs, score) and keeps the
 * personal best time per floor, with a note when it improves.
 *
 * <p>Publishes {@code dungeon.best_seconds} (the current floor's best), {@code dungeon.runs_session},
 * {@code dungeon.last_score} and {@code dungeon.run_lag}; fires {@code dungeon.run_finished} (fields {@code floor},
 * {@code score}, {@code rank}, {@code seconds}, {@code best}) and, once per won run,
 * {@code dungeon.boss_defeated} (field {@code floor}). The best time is kept as the setting
 * {@code dungeons.stats.best.<floor>} (seconds, 0 for none), so it survives restarts. The end of a run also makes the
 * {@link RunSummary} that the dungeon card then shows.
 */
@RegisterFeature(id = "dungeons.stats", islands = {"dungeon"})
public final class DungeonStats implements Feature {
    public static final ValueKey<Long> BEST = ValueKey.of("dungeon.best_seconds", Long.class);
    public static final ValueKey<Long> RUNS = ValueKey.of("dungeon.runs_session", Long.class);
    public static final ValueKey<Long> LAST_SCORE = ValueKey.of("dungeon.last_score", Long.class);
    /** Seconds the server fell behind since Mort's line. Absent when that was missed or no server time came. */
    public static final ValueKey<Double> LAG = ValueKey.of("dungeon.run_lag", Double.class);
    public static final Id TRACKER = Id.of("dungeons");
    public static final Setting<Boolean> PB_ALERT = Setting.toggle("dungeons.stats.pb_alert", true);

    /** A run that ended with its boss dead; {@code dungeon.run_finished} also fires for failed runs. */
    static final Id BOSS_DEFEATED = Id.of("dungeon.boss_defeated");

    /** Source: Skyblocker DungeonManager.java, Odin ExtraStats.kt; OBSERVED */
    public static final TextPattern TEAM_SCORE = TextPattern.anchored("chat.dungeon.team_score", "Team Score:",
            "^\\s*Team Score: (?<score>\\d+) \\((?<rank>S\\+|S|A|B|C|D)\\)\\s?(?:\\(NEW RECORD!\\))?\\s*$",
            "                         Team Score: 287 (S)", "Team Score: 300 (S+)", "  Team Score: 317 (S+) (NEW RECORD!)");

    /** The personal best setting for a floor such as {@code F7}. */
    static Setting<Long> best(String floor) {
        return Setting.wholeNumber("dungeons.stats.best." + floor.toLowerCase(Locale.ROOT), 0, 0, 86_400);
    }

    private static final Id SCORE_CARD = Id.of("dungeons.score");
    private static final Setting<Boolean> SCORE_ON = Setting.toggle("dungeons.score.enabled", true);

    private Settings settings;
    private Hud hud;
    private Alerts alerts;
    /** Read here, not from the score card, which the player can switch off. */
    private final RunClock clock = new RunClock();
    private ValuePublisher<Long> best;
    private final TickClock ticks = new TickClock();
    private InstantSource time;
    private ValuePublisher<Double> lag;
    /** When Mort opened the run, null when that was not seen or the run is over. */
    private Long started;
    private ValuePublisher<RunSummary> summary;
    /** The defeat line came before the score. */
    private boolean defeated;
    /** What a low-scored run still owes until the defeat line proves it was a win. */
    private Runnable unproven;

    @Override
    public void activate(FeatureContext context) {
        DungeonClock.READING.join(context);
        Values values = context.service(Values.class);
        settings = context.service(Settings.class);
        hud = context.service(Hud.class);
        alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        Tracker tracker = context.service(Trackers.class).tracker(TRACKER);
        best = context.own(values.publish(BEST));
        summary = context.own(values.publish(RunSummary.KEY));
        time = context.service(InstantSource.class);
        lag = context.own(values.publish(LAG));
        forgetLag();
        context.on(ConnectionSample.class, sample -> {
            if (sample.fresh()) forgetLag();
            ticks.accept(sample, time.millis());
        });
        context.on(ServerHeartbeat.class, beat -> ticks.accept(beat, time.millis()));
        context.own(values.observe(SkyblockValues.SERVER, server -> forgetLag()));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), SplitCues.START, m -> start()));
        context.scheduler().every(20, this::measureLag);
        ValuePublisher<Long> runs = context.own(values.publish(RUNS));
        ValuePublisher<Long> last = context.own(values.publish(LAST_SCORE));
        runs.set(Math.round(tracker.session("runs")));
        context.own(tracker.onReset(() -> runs.set(0L)));

        context.on(SidebarChanged.class, change -> sidebar(change.sidebar()));
        sidebar(context.service(SkyblockState.class).sidebar());

        context.own(context.service(ChatPatterns.class).on(context.featureId(), TEAM_SCORE, m -> {
            String floor = clock.floor() == null ? "" : clock.floor();
            long seconds = clock.seconds();
            long score = m.number("score");
            String rank = m.group("rank");
            String f = floor.toLowerCase(Locale.ROOT);
            tracker.add("runs", 1);
            if (!f.isEmpty()) {
                tracker.add("runs_" + f, 1);
                tracker.add("score_" + f, score);
                if (rank.equals("S+")) {
                    tracker.add("s_plus_" + f, 1);
                }
            }
            runs.set(Math.round(tracker.session("runs")));
            last.set(score);
            measureLag();
            started = null;
            // A failed run also ends with a Team Score, but 30% lower: never an S.
            boolean won = defeated || rank.startsWith("S");
            var result = new RunSummary(floor, seconds, score, rank, won, floor.isEmpty() ? 0 : settings.get(best(floor)),
                    values.get(DungeonRun.LOSSES).map(DungeonRun.Losses::points).orElse(List.of()),
                    values.get(LAG).orElse(0.0));
            summary.set(result);
            defeated = false;
            unproven = won ? null : () -> {
                summary.set(result.victory());
                saveBest(floor, seconds);
                triggers.fire(BOSS_DEFEATED, Map.of("floor", floor));
            };
            boolean newBest = won && saveBest(floor, seconds);
            triggers.fire(Id.of("dungeon.run_finished"), Map.of("floor", floor, "score", score, "rank", rank,
                    "seconds", seconds, "best", newBest));
            if (won) triggers.fire(BOSS_DEFEATED, Map.of("floor", floor));
        }));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), SplitCues.END, m -> {
            defeated = unproven == null;
            if (unproven != null) unproven.run();
            unproven = null;
        }));
    }

    private void start() {
        // Mort says a second line a few seconds later.
        if (started != null && time.millis() - started < 60_000) return;
        started = time.millis();
        measureLag();
    }

    private void forgetLag() {
        started = null;
        ticks.clear();
        lag.clear();
    }

    private void measureLag() {
        if (started == null) return;
        var lost = ticks.lagMillis(started, time.millis());
        if (lost.isPresent()) lag.set(Math.max(0, Math.round(lost.getAsDouble() / 100)) / 10.0);
        else lag.clear();
    }

    private void sidebar(Sidebar sidebar) {
        String before = clock.floor();
        boolean fresh = clock.update(DungeonText.lines(sidebar));
        if (fresh && before != null) {
            // Another run on the same connection owes nothing to the one before.
            defeated = false;
            unproven = null;
            summary.clear();
        }
        if (fresh) showBest();
    }

    private void showBest() {
        long seconds = settings.get(best(clock.floor()));
        if (seconds > 0) best.set(seconds);
        else best.clear();
    }

    private boolean saveBest(String floor, long seconds) {
        if (floor.isEmpty() || seconds <= 0) return false;
        Setting<Long> setting = best(floor);
        long old = settings.get(setting);
        if (old != 0 && seconds >= old) return false;
        settings.set(setting, seconds);
        best.set(seconds);
        if (old > 0 && settings.get(PB_ALERT)) {
            // The run card has the row "New best". The line is for players without that card.
            if (!settings.get(SCORE_ON) || !hud.switchedOn(SCORE_CARD)) alerts.chat("New best on " + floor + ": " + DungeonRun.clock(seconds));
            alerts.sound(Alerts.Sound.LEVEL_UP);
        }
        return old > 0;
    }
}
