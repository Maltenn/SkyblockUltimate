package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.SplitCues.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "dungeons.splits", islands = {"dungeon"})
public final class DungeonSplits implements Feature {
    public static final ValueKey<String> SPLIT = ValueKey.of("dungeon.split", String.class);
    public static final ValueKey<Double> SECONDS = ValueKey.of("dungeon.split_seconds", Double.class);
    public static final ValueKey<Double> DELTA = ValueKey.of("dungeon.split_delta", Double.class);
    public static final ValueKey<Double> BOSS = ValueKey.of("dungeon.boss_seconds", Double.class);
    public static final ValueKey<Double> SUM = ValueKey.of("dungeon.sum_of_best", Double.class);

    private InstantSource clock;
    private Scheduler scheduler;
    private Subscription awaitingDefeat;
    private Values values;
    private SkyblockState state;
    private Tracker tracker;
    private Triggers triggers;
    private ValuePublisher<String> name;
    private ValuePublisher<Double> seconds;
    private ValuePublisher<Double> delta;
    private ValuePublisher<Double> boss;
    private ValuePublisher<Double> sum;
    private ValuePublisher<SplitHud.Table> table;

    /** The run being timed, none while {@code floor} is null. */
    private static final class Route {
        private String floor;
        private long origin;
        private List<Step> steps;
        private SplitRecords records;
        private long[] marks;
        private int index;
        private long last;
        private long bossStart;
    }

    private static final KeptRun<Route> RUN = new KeptRun<>();
    private final RunClock run = new RunClock();
    private Route route = new Route();

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        state = context.service(SkyblockState.class);
        scheduler = context.scheduler();
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        RUN.open(context);
        name = context.own(values.publish(SPLIT));
        seconds = context.own(values.publish(SECONDS));
        delta = context.own(values.publish(DELTA));
        boss = context.own(values.publish(BOSS));
        sum = context.own(values.publish(SUM));
        table = context.own(values.publish(SplitHud.TABLE));
        context.own(context.service(Hud.class).add(SplitHud.widget()));

        ChatPatterns chat = context.service(ChatPatterns.class);
        var cues = new HashSet<TextPattern>();
        for (String f : List.of("F1", "F2", "F3", "F4", "F5", "F6", "M7")) {
            route(f).forEach(step -> cues.add(step.cue()));
        }
        for (TextPattern cue : cues) {
            context.own(chat.on(context.featureId(), cue, this::advance));
        }
        context.own(chat.on(context.featureId(), START, m -> start()));
        context.own(chat.on(context.featureId(), DungeonStats.TEAM_SCORE, m -> scored()));
        context.on(ProfileChanged.class, e -> {
            // The first profile line after a rejoin is not a switch.
            if (e.previous().isPresent()) abort();
        });
        context.own(values.observe(DungeonRun.FLOOR, f -> {
            if (route.floor != null && !f.orElse("").equals(route.floor)) {
                // Also withdrawn by a disconnect: leave the kept run alone.
                route = new Route();
                abort();
            }
        }));
        context.own(values.observe(DungeonRun.SECONDS, s -> s.ifPresent(this::sync)));
        context.on(SidebarChanged.class, e -> sidebar(e.sidebar()));
        sidebar(state.sidebar());
        context.scheduler().every(2, this::refresh);
    }

    private void sidebar(Sidebar sidebar) {
        run.update(DungeonText.lines(sidebar));
        var before = route;
        route = RUN.sync(values, run, clock.millis(), route);
        if (route != before && route.floor != null) begin();
    }

    /** The defeat line can come right after the score. Without it the run failed. */
    private void scored() {
        if (route.floor == null || route.index != route.steps.size() - 1) {
            abort();
            return;
        }
        if (awaitingDefeat != null) return;
        awaitingDefeat = scheduler.after(20, this::abort);
    }

    private void abort() {
        if (awaitingDefeat != null) awaitingDefeat.close();
        awaitingDefeat = null;
        route.floor = null;
        name.clear();
        seconds.clear();
        delta.clear();
        boss.clear();
        sum.clear();
        table.clear();
    }

    private void start() {
        if (route.floor != null) {
            return; // Mort can give both instructions.
        }
        route.floor = DungeonText.floor(DungeonText.lines(state.sidebar())).or(() -> values.get(DungeonRun.FLOOR))
                .orElse(null);
        if (route.floor == null) {
            return;
        }
        route.origin = clock.millis();
        route.steps = route(route.floor);
        route.index = 0;
        route.last = 0;
        route.bossStart = -1;
        route.marks = new long[route.steps.size()];
        route.records = new SplitRecords(tracker, route.floor, route.steps.size());
        begin();
    }

    private void begin() {
        if (route.records.sum() > 0) {
            sum.set(route.records.sum() / 1000.0);
        }
        refresh();
    }

    private void sync(long sidebar) {
        if (route.floor != null && sidebar > 0) {
            long now = clock.millis();
            if (Math.abs(now - route.origin - sidebar * 1000) > 2000) {
                route.origin = now - sidebar * 1000;
            }
        }
    }

    private void refresh() {
        if (route.floor == null) {
            return;
        }
        long elapsed = Math.max(route.last, clock.millis() - route.origin);
        long live = elapsed - route.last;
        name.set(route.steps.get(route.index).name());
        seconds.set(live / 1000.0);
        if (route.records.segments[route.index] > 0) {
            delta.set((live - route.records.segments[route.index]) / 1000.0);
        } else {
            delta.clear();
        }
        if (route.bossStart >= 0) {
            boss.set((elapsed - route.bossStart) / 1000.0);
        }
        table.set(SplitHud.snapshot(route.steps, route.records, route.marks, route.index, live));
    }

    private void advance(TextMatch match) {
        if (route.floor == null) {
            return;
        }
        TextPattern cue = match.pattern();
        int next = route.index;
        while (next < route.steps.size() && route.steps.get(next).cue() != cue) {
            next++;
        }
        if (next == route.steps.size() || (cue == ENTRY && !BOSSES.get(route.floor.charAt(1) - '0').equals(match.group("boss")))) {
            return;
        }
        // The sidebar can update between the score feature's half-second polls.
        var side = DungeonText.lines(state.sidebar());
        if (!DungeonText.floor(side).orElse(route.floor).equals(route.floor)) {
            abort();
            return;
        }
        long sidebar = DungeonText.seconds(side).orElseGet(() -> values.get(DungeonRun.SECONDS).orElse(0L));
        sync(sidebar);
        boolean finish = cue == END;
        long elapsed = finish ? sidebar * 1000 : Math.max(route.last, clock.millis() - route.origin);
        if (finish && (elapsed <= 0 || elapsed < route.last)) {
            abort();
            return;
        }
        route.marks[next] = elapsed;
        if (cue == ENTRY || (route.floor.equals("E") && cue == OPEN)) {
            route.bossStart = elapsed;
        }
        route.last = elapsed;
        route.index = next + 1;
        if (finish) {
            route.records.save(tracker, route.marks);
        } else {
            refresh();
        }
        fire(next, false);
        if (finish) {
            // Only successful runs can announce personal bests.
            for (int i = 0; i < route.marks.length; i++) {
                long time = SplitRecords.segment(route.marks, i);
                if (time > 0 && (route.records.segments[i] == 0 || time < route.records.segments[i])) {
                    fire(i, true);
                }
            }
            abort();
        }
    }

    private void fire(int i, boolean pb) {
        long time = SplitRecords.segment(route.marks, i);
        long best = route.records.segments[i];
        triggers.fire(Id.of(pb ? "dungeon.split_pb" : "dungeon.split"), Map.of(
                "name", route.steps.get(i).name(), "segment", time / 1000.0, "cumulative", route.marks[i] / 1000.0,
                "best_segment", best / 1000.0, "delta", best == 0 || time == 0 ? 0.0 : (time - best) / 1000.0));
    }
}
