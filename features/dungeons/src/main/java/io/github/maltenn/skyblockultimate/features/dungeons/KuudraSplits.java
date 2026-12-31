package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.KuudraCues.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.KuudraSplitCard.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;
import java.util.stream.IntStream;

@RegisterFeature(id = "dungeons.kuudra_splits", islands = {"kuudras_hollow", "kuudra"})
public final class KuudraSplits implements Feature {
    private static final String ID = "dungeons.kuudra_splits";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> LINES = Setting.toggle(ID + ".lines", false);
    public static final Setting<Boolean> SUMMARY = Setting.toggle(ID + ".summary", true);
    public static final Setting<Boolean> TICKS = Setting.toggle(ID + ".ticks", true);
    public static final Setting<Boolean> BEST_SOUND = Setting.toggle(ID + ".best_sound", false);
    public static final Setting<Long> RESULT_SECONDS = Setting.wholeNumber(ID + ".result_seconds", 20, 0, 120);

    public static final ValueKey<String> SPLIT = ValueKey.of("kuudra.split", String.class);
    public static final ValueKey<Double> SECONDS = ValueKey.of("kuudra.split_seconds", Double.class);
    public static final ValueKey<Double> DELTA = ValueKey.of("kuudra.split_delta", Double.class);
    public static final ValueKey<Double> TOTAL = ValueKey.of("kuudra.run_seconds", Double.class);
    public static final ValueKey<Double> PACE = ValueKey.of("kuudra.run_pace", Double.class);
    public static final ValueKey<Double> LAG = ValueKey.of("kuudra.run_lag", Double.class);
    public static final ValueKey<Double> BEST = ValueKey.of("kuudra.run_best", Double.class);
    public static final ValueKey<Double> SUM = ValueKey.of("kuudra.sum_of_best", Double.class);
    public static final ValueKey<Double> LAST = ValueKey.of("kuudra.last_run_seconds", Double.class);
    private static final ValueKey<KuudraSplitCard> CARD = ValueKey.of("kuudra.split_card", KuudraSplitCard.class);

    private final TickClock ticks = new TickClock();
    private FeatureContext context;
    private InstantSource time;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private SkyblockState state;
    private ValuePublisher<String> name;
    private ValuePublisher<Double> seconds, delta, total, pace, lag, best, sum, last;
    private ValuePublisher<KuudraSplitCard> card;
    private KuudraSplitCard shown;
    private Subscription task;
    private String server;
    private KuudraRun run;
    private SplitRecords records;
    private long finishedAt;
    private OptionalDouble measured;
    private long sidebar;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        time = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        state = context.service(SkyblockState.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        var values = context.service(Values.class);
        name = context.own(values.publish(SPLIT));
        seconds = context.own(values.publish(SECONDS));
        delta = context.own(values.publish(DELTA));
        total = context.own(values.publish(TOTAL));
        pace = context.own(values.publish(PACE));
        lag = context.own(values.publish(LAG));
        best = context.own(values.publish(BEST));
        sum = context.own(values.publish(SUM));
        last = context.own(values.publish(LAST));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Kuudra splits")
                .placement(Placement.below(Id.of("combat.kuudra_supplies"), 4)).show(Show.WHEN_ACTIVE)
                .activity(CARD).happening(v -> v.get(CARD).isPresent()).content(KuudraSplits::content)
                .preview(CARD, preview()).build()));

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), START, m -> start()));
        for (var cue : List.of(SUPPLIES, READY, STUN, LAIR, DOWN)) {
            context.own(chat.on(context.featureId(), cue, m -> update(cue, false)));
        }
        context.own(triggers.listen(Id.of("combat.kuudra_phase"), event -> {
            if ("build".equals(event.get("phase"))) update(null, true);
        }));
        context.on(ProfileChanged.class, e -> reset());
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> reset()));
        context.on(ConnectionSample.class, sample -> {
            if (sample.fresh()) reset();
            ticks.accept(sample, time.millis());
        });
        context.on(ServerHeartbeat.class, beat -> ticks.accept(beat, time.millis()));
        server = values.get(SkyblockValues.SERVER).orElse(null);
        context.own(values.observe(SkyblockValues.SERVER, value -> value.ifPresent(id -> {
            if (server != null && !server.equals(id)) reset();
            server = id;
        })));
        for (var setting : List.of(HUD, LINES, SUMMARY, TICKS, BEST_SOUND, RESULT_SECONDS)) {
            context.own(settings.onChange(setting, v -> refresh()));
        }
    }

    static Element content(ValueReader values) {
        return values.get(CARD).map(c -> c.render(values.get(HudWidget.EXPANDED).orElse(false)))
                .orElse(Element.EMPTY);
    }

    private void reset() {
        drop();
        ticks.clear();
        last.clear();
    }

    private void clearLive() {
        name.clear();
        seconds.clear();
        delta.clear();
        total.clear();
        pace.clear();
        lag.clear();
        best.clear();
        sum.clear();
    }

    private void drop() {
        run = null;
        records = null;
        clearLive();
        show(null);
        if (task != null) task.close();
        task = null;
    }

    private void show(KuudraSplitCard next) {
        if (Objects.equals(shown, next)) return;
        shown = next;
        if (next == null) card.clear();
        else card.set(next);
    }

    private void start() {
        drop();
        long now = time.millis();
        run = new KuudraRun(now, ticks.since(now, now));
        task = context.scheduler().every(2, this::refresh);
        refresh();
    }

    private void refresh() { update(null, false); }

    private void update(TextPattern cue, boolean delivery) {
        if (run == null) return;
        long now = time.millis();
        if (records != null && run.index == run.marks.length) {
            if (cue == null && !delivery) displayResult(now);
            return;
        }
        var lines = DungeonText.lines(state.sidebar());
        int tier = DungeonText.find(lines, TIER).map(m -> Integer.parseInt(m.group("tier"))).orElse(0);
        if (!run.valid(now, tier, cue != null || delivery)) {
            drop();
            return;
        }
        if (run.tier == 0) return;
        if (records == null) records = new SplitRecords(tracker, "T" + run.tier, run.steps.size());
        int before = run.index;
        var reading = ticks.since(run.start, now);
        if (delivery) run.delivered(now, reading);
        run.advance(now, cue, reading);
        var delay = ticks.lagMillis(run.start, now);
        measured = delay.isPresent() ? OptionalDouble.of(delay.getAsDouble() / 1000) : OptionalDouble.empty();
        sidebar = DungeonText.seconds(lines).orElse(-1);
        boolean done = run.index == run.marks.length;
        if (done) {
            finishedAt = now;
            records.save(tracker, run.marks);
            clearLive();
            last.set(run.last() / 1000.0);
        }
        for (int i = before; i < run.index; i++) {
            if (run.steps.get(i).cue() == cue || run.marks[i] > 0) phase(i);
        }
        if (done) {
            finish(snapshot(now));
            displayResult(now);
        } else {
            publish(now);
        }
    }

    private KuudraSplitCard snapshot(long now) {
        var table = SplitHud.snapshot(run.steps, records, run.marks, run.index, run.elapsed(now) - run.last());
        List<Double> times = settings.get(TICKS)
                ? IntStream.range(0, run.index).mapToObj(run::tickSeconds).toList() : List.of();
        return new KuudraSplitCard(run.tier, table, run.elapsed(now), run.pace(now, records.segments),
                times, measured, sidebar);
    }

    private void displayResult(long now) {
        if (now - finishedAt >= settings.get(RESULT_SECONDS) * 1000) drop();
        else show(settings.get(HUD) ? snapshot(finishedAt) : null);
    }

    private void publish(long now) {
        long live = run.elapsed(now) - run.last();
        long previous = records.segments[run.index];
        name.set(run.steps.get(run.index).name().toLowerCase(Locale.ROOT));
        seconds.set(live / 1000.0);
        if (previous > 0) delta.set((live - previous) / 1000.0);
        else delta.clear();
        total.set(run.elapsed(now) / 1000.0);
        if (measured.isPresent()) lag.set(measured.getAsDouble());
        else lag.clear();
        known(pace, run.pace(now, records.segments));
        known(best, records.cumulative[run.marks.length - 1]);
        known(sum, records.sum());
        show(settings.get(HUD) ? snapshot(now) : null);
    }

    private static void known(ValuePublisher<Double> value, long millis) {
        if (millis > 0) value.set(millis / 1000.0);
        else value.clear();
    }

    private void phase(int i) {
        long duration = SplitRecords.segment(run.marks, i);
        long pb = records.segments[i];
        String label = run.steps.get(i).name();
        boolean comparable = duration > 0 && pb > 0;
        triggers.fire(Id.of("kuudra.split"), Map.of("tier", run.tier, "name", label,
                "seconds", duration == 0 ? -1.0 : duration / 1000.0, "ticks", run.tickSeconds(i),
                "total", run.marks[i] / 1000.0, "best", pb / 1000.0,
                "delta", comparable ? (duration - pb) / 1000.0 : 0.0, "new_best", comparable && duration < pb));
        if (settings.get(LINES) && (i + 1 < run.marks.length || !settings.get(SUMMARY))) {
            alerts.asked(duration == 0 ? label + ": time not known" : String.format(Locale.ROOT, "%s %.2fs · %s",
                    label, duration / 1000.0, pb == 0 ? "first" : difference(duration, pb, true) + "s vs best"), 3);
        }
    }

    private void finish(KuudraSplitCard result) {
        long pb = result.best();
        triggers.fire(Id.of("kuudra.run_done"), Map.of("tier", run.tier, "seconds", run.last() / 1000.0,
                "lag", measured.orElse(-1), "best", pb / 1000.0,
                "delta", pb > 0 ? (run.last() - pb) / 1000.0 : 0.0, "new_best", result.improved(),
                "phase_bests", result.phaseBests()));
        if (settings.get(SUMMARY)) {
            alerts.line("Kuudra T" + run.tier + " " + clock(run.last()) + " · " + (pb == 0 ? "first"
                    : difference(run.last(), pb, false) + (result.improved() ? "s, new best" : "s vs best")), 6);
        }
        if (result.improved() && settings.get(BEST_SOUND)) alerts.sound(Alerts.Sound.LEVEL_UP);
    }
}
