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

    private String floor;
    private long origin;
    private List<Step> steps;
    private SplitRecords records;
    private long[] marks;
    private int index;
    private long last;
    private long bossStart;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        state = context.service(SkyblockState.class);
        scheduler = context.scheduler();
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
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
        context.on(ProfileChanged.class, e -> abort());
        context.own(values.observe(DungeonRun.FLOOR, f -> {
            if (floor != null && !f.orElse("").equals(floor)) {
                abort();
            }
        }));
        context.own(values.observe(DungeonRun.SECONDS, s -> s.ifPresent(this::sync)));
        context.scheduler().every(2, this::refresh);
    }

    /** The defeat line can come right after the score. Without it the run failed. */
    private void scored() {
        if (floor == null || index != steps.size() - 1) {
            abort();
            return;
        }
        if (awaitingDefeat != null) return;
        awaitingDefeat = scheduler.after(20, this::abort);
    }

    private void abort() {
        if (awaitingDefeat != null) awaitingDefeat.close();
        awaitingDefeat = null;
        floor = null;
        name.clear();
        seconds.clear();
        delta.clear();
        boss.clear();
        sum.clear();
        table.clear();
    }

    private void start() {
        if (floor != null) {
            return; // Mort can give both instructions.
        }
        floor = DungeonText.floor(DungeonText.lines(state.sidebar())).or(() -> values.get(DungeonRun.FLOOR))
                .orElse(null);
        if (floor == null) {
            return;
        }
        origin = clock.millis();
        steps = route(floor);
        index = 0;
        last = 0;
        bossStart = -1;
        marks = new long[steps.size()];
        records = new SplitRecords(tracker, floor, steps.size());
        if (records.sum() > 0) {
            sum.set(records.sum() / 1000.0);
        }
        refresh();
    }

    private void sync(long sidebar) {
        if (floor != null && sidebar > 0) {
            long now = clock.millis();
            if (Math.abs(now - origin - sidebar * 1000) > 2000) {
                origin = now - sidebar * 1000;
            }
        }
    }

    private void refresh() {
        if (floor == null) {
            return;
        }
        long elapsed = Math.max(last, clock.millis() - origin);
        long live = elapsed - last;
        name.set(steps.get(index).name());
        seconds.set(live / 1000.0);
        if (records.segments[index] > 0) {
            delta.set((live - records.segments[index]) / 1000.0);
        } else {
            delta.clear();
        }
        if (bossStart >= 0) {
            boss.set((elapsed - bossStart) / 1000.0);
        }
        table.set(SplitHud.snapshot(steps, records, marks, index, live));
    }

    private void advance(TextMatch match) {
        if (floor == null) {
            return;
        }
        TextPattern cue = match.pattern();
        int next = index;
        while (next < steps.size() && steps.get(next).cue() != cue) {
            next++;
        }
        if (next == steps.size() || (cue == ENTRY && !BOSSES.get(floor.charAt(1) - '0').equals(match.group("boss")))) {
            return;
        }
        // The sidebar can update between the score feature's half-second polls.
        var side = DungeonText.lines(state.sidebar());
        if (!DungeonText.floor(side).orElse(floor).equals(floor)) {
            abort();
            return;
        }
        long sidebar = DungeonText.seconds(side).orElseGet(() -> values.get(DungeonRun.SECONDS).orElse(0L));
        sync(sidebar);
        boolean finish = cue == END;
        long elapsed = finish ? sidebar * 1000 : Math.max(last, clock.millis() - origin);
        if (finish && (elapsed <= 0 || elapsed < last)) {
            abort();
            return;
        }
        marks[next] = elapsed;
        if (cue == ENTRY || (floor.equals("E") && cue == OPEN)) {
            bossStart = elapsed;
        }
        last = elapsed;
        index = next + 1;
        if (finish) {
            records.save(marks);
        } else {
            refresh();
        }
        fire(next, false);
        if (finish) {
            // Only successful runs can announce personal bests.
            for (int i = 0; i < marks.length; i++) {
                long time = SplitRecords.segment(marks, i);
                if (time > 0 && (records.segments[i] == 0 || time < records.segments[i])) {
                    fire(i, true);
                }
            }
            abort();
        }
    }

    private void fire(int i, boolean pb) {
        long time = SplitRecords.segment(marks, i);
        long best = records.segments[i];
        triggers.fire(Id.of(pb ? "dungeon.split_pb" : "dungeon.split"), Map.of(
                "name", steps.get(i).name(), "segment", time / 1000.0, "cumulative", marks[i] / 1000.0,
                "best_segment", best / 1000.0, "delta", best == 0 || time == 0 ? 0.0 : (time - best) / 1000.0));
    }
}
