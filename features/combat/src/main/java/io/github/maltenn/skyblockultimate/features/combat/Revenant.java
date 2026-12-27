package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "combat.revenant")
public final class Revenant implements Feature {
    private static final String PREFIX = "combat.revenant.";
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Boolean> BACK_OFF = Setting.toggle(PREFIX + "back_off", true);
    public static final Setting<Boolean> LABEL = Setting.toggle(PREFIX + "label", true);
    public static final Setting<Boolean> RING = Setting.toggle(PREFIX + "ring", true);
    public static final Setting<Boolean> LEARN = Setting.toggle(PREFIX + "learn", true).more();
    public static final Setting<Long> RADIUS = Setting.wholeNumber(PREFIX + "radius", 7, 3, 15);
    public static final Setting<Long> BOOM_TENTHS = Setting.wholeNumber(PREFIX + "boom_tenths", 50, 10, 100);
    public static final Setting<String> COLOR_DANGER = Setting.color(PREFIX + "color_danger", "FFFF5555");
    public static final Setting<String> COLOR_SAFE = Setting.color(PREFIX + "color_safe", "FF7DCFFF");

    public static final ValueKey<String> STATE = ValueKey.of("slayer.revenant_state", String.class);
    public static final ValueKey<Double> SECONDS = ValueKey.of("slayer.revenant_boom_seconds", Double.class);
    public static final ValueKey<Double> LENGTH = ValueKey.of("slayer.revenant_boom_length", Double.class);
    public static final ValueKey<Boolean> LEARNED = ValueKey.of("slayer.revenant_boom_learned", Boolean.class);
    public static final ValueKey<Double> DISTANCE = ValueKey.of("slayer.revenant_boom_distance", Double.class);
    public static final ValueKey<Boolean> INSIDE = ValueKey.of("slayer.revenant_boom_inside", Boolean.class);
    public static final ValueKey<Double> LAST = ValueKey.of("slayer.revenant_boom_last", Double.class);
    public static final ValueKey<Double> GAP = ValueKey.of("slayer.revenant_boom_gap", Double.class);
    public static final ValueKey<Long> BOOMS = ValueKey.of("slayer.revenant_booms", Long.class);

    private ValuePublisher<String> state;
    private ValuePublisher<Double> seconds;
    private ValuePublisher<Double> length;
    private ValuePublisher<Boolean> learned;
    private ValuePublisher<Double> distance;
    private ValuePublisher<Boolean> inside;
    private ValuePublisher<Double> last;
    private ValuePublisher<Double> gap;
    private ValuePublisher<Long> booms;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private InstantSource clock;
    private Scheduler scheduler;
    private Mobs mobs;
    private WorldShapes.Handle shapes;
    private Subscription demand, ticker;
    private Mob boss;
    private BoomPhase phase;
    private BoomTiming timing;
    private boolean missing, warned, danger;
    private double range;

    @Override
    public void activate(FeatureContext context) {
        SlayerSidebar.READING.join(context);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(Id.of("revenant"));
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        mobs = context.service(Mobs.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.meaning(0xFF5555, Tone.DANGER);
        shapes.meaning(0x7DCFFF, Tone.SUCCESS);
        var values = context.service(Values.class);
        state = context.own(values.publish(STATE));
        seconds = context.own(values.publish(SECONDS));
        length = context.own(values.publish(LENGTH));
        learned = context.own(values.publish(LEARNED));
        distance = context.own(values.publish(DISTANCE));
        inside = context.own(values.publish(INSIDE));
        last = context.own(values.publish(LAST));
        gap = context.own(values.publish(GAP));
        booms = context.own(values.publish(BOOMS));
        context.own(() -> {
            if (ticker != null) ticker.close();
            if (demand != null) demand.close();
        });
        quest(values.get(SlayerTracker.BOSS));
        context.own(values.observe(SlayerTracker.BOSS, this::quest));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        for (var setting : List.of(RADIUS, LABEL, RING, COLOR_DANGER, COLOR_SAFE, BOOM_TENTHS, LEARN, BACK_OFF)) {
            context.own(settings.onChange(setting, ignored -> update()));
        }
        context.on(MobDied.class, death -> {
            if (boss != null && boss.id() == death.id()) reset();
        });
        context.on(MobsUpdated.class, ignored -> read());
    }

    private void quest(Optional<String> name) {
        if (name.orElse("").equals("Revenant Horror V")) {
            if (demand == null) demand = mobs.need();
        } else if (demand != null) {
            demand.close();
            demand = null;
            reset();
        }
    }

    private void reset() {
        if (boss == null) return;
        phase.gone(clock.millis()).ifPresent(this::handle);
        boss = null;
        last.clear();
        gap.clear();
        booms.clear();
        length.clear();
        learned.clear();
    }

    private void read() {
        if (demand == null) return;
        // A server transfer clears the entire capture before the sidebar changes.
        if (mobs.player().isEmpty()) {
            reset();
            return;
        }
        long now = clock.millis();
        if (boss != null && phase.expired(now)) reset();
        // The charge tag can replace the health line and even the parsed name.
        Mob current = boss == null ? null : mobs.nearby().stream()
                .filter(m -> m.id() == boss.id()).findFirst().orElse(null);
        if (current == null) {
            current = mobs.nearby().stream().filter(m -> m.ownedByPlayer() && m.boss()
                    && (m.name().equalsIgnoreCase("Atoned Horror") || m.name().equalsIgnoreCase("Revenant Horror")))
                    .findFirst().orElse(null);
        }
        if (current == null) {
            if (boss != null) {
                missing = true;
                phase.missing(now);
                shapes.set(List.of());
            }
            return;
        }
        if (boss == null || current.id() != boss.id()) {
            reset();
            phase = new BoomPhase();
            timing = BoomTiming.decode(tracker.label("boom").orElse(""));
            booms.set(0L);
        }
        boss = current;
        missing = false;
        var player = mobs.player().orElseThrow();
        range = Math.hypot(player.x() - boss.position().x(), player.z() - boss.position().z());
        danger = range <= settings.get(RADIUS);
        boolean tag = BloodfiendRead.tags(boss, mobs.nameTags()).stream()
                .anyMatch(line -> RevenantPatterns.BOOM.compiled().matcher(line).find());
        phase.read(now, tag).ifPresentOrElse(this::handle, this::update);
    }

    private void handle(BoomPhase.Event event) {
        switch (event) {
            case BoomPhase.Started e -> {
                warned = false;
                gap.set(e.gap());
                booms.set(e.index());
                state.set("charging");
                ticker = scheduler.every(2, this::refresh);
                if (settings.get(TITLE)) alerts.title("Boom!", 1.5);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
                update();
                triggers.fire(Id.of("slayer.revenant_boom"), Map.of("index", e.index(),
                        "seconds", duration(), "distance", range, "inside", danger));
            }
            case BoomPhase.Ended e -> {
                ticker.close();
                ticker = null;
                shapes.set(List.of());
                state.clear();
                seconds.clear();
                distance.clear();
                inside.clear();
                last.set(e.lasted());
                if (e.measured() && settings.get(LEARN)) {
                    timing.add(e.lasted());
                    tracker.setLabel("boom", timing.encode());
                }
                update();
                triggers.fire(Id.of("slayer.revenant_boom_end"), Map.of("lasted", e.lasted(),
                        "measured", e.measured(), "inside", danger));
            }
        }
    }

    private double duration() {
        long tenths = settings.get(BOOM_TENTHS);
        return settings.get(LEARN) ? timing.length(tenths) : tenths / 10.0;
    }

    private void update() {
        if (boss == null) return;
        length.set(duration());
        learned.set(settings.get(LEARN) && timing.learned());
        if (ticker == null) return;
        danger = range <= settings.get(RADIUS);
        distance.set(range);
        inside.set(danger);
        refresh();
    }

    private void refresh() {
        long now = clock.millis();
        if (phase.expired(now)) {
            reset();
            return;
        }
        double remaining = phase.left(now, duration());
        double left = round(remaining);
        seconds.set(left);
        if (missing) return;
        if (!warned && remaining <= 2 && danger && settings.get(BACK_OFF)) {
            warned = true;
            alerts.urgent("Back off", 1.5);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        }
        var key = danger ? COLOR_DANGER : COLOR_SAFE;
        int color = ColorCode.of(settings.get(key), key);
        var draw = new ArrayList<Shape>();
        if (settings.get(RING)) {
            var center = boss.position().add(0, .1, 0);
            long radius = settings.get(RADIUS);
            var start = center.add(radius, 0, 0);
            var from = start;
            for (int i = 1; i <= 32; i++) {
                double angle = i * Math.PI / 16;
                var to = i == 32 ? start : center.add(radius * Math.cos(angle), 0, radius * Math.sin(angle));
                draw.add(new Shape.Line(from, to, color, false));
                from = to;
            }
        }
        if (settings.get(LABEL)) {
            double height = boss.box().map(box -> box.max().y() - boss.position().y()).orElse(2.9);
            String text = "Boom " + display(left, settings.get(LEARN) && timing.learned());
            draw.add(new Shape.Label(boss.position().add(0, height + .6, 0), text, color, false, false));
        }
        double top = boss.box().map(box -> box.max().y() - boss.position().y()).orElse(2.9);
        shapes.set(draw, danger && !draw.isEmpty()
                ? List.of(new Shape.Label(boss.position().add(0, top + .95, 0), "Too close", color, false, false)) : List.of());
    }

    private static double round(double n) {
        return Math.round(n * 10) / 10.0;
    }

    private static String display(double left, boolean known) {
        return left == 0 ? "now" : "in " + (known ? "" : "~") + left + "s";
    }

    static void rows(List<Element> rows, ValueReader values) {
        if (values.get(STATE).isEmpty()) return;
        double left = values.get(SECONDS).orElse(0.0);
        boolean danger = values.get(INSIDE).orElse(false);
        Tone tone = danger ? Tone.DANGER : Tone.WARNING;
        String text = display(left, values.get(LEARNED).orElse(false))
                + " · " + round(values.get(DISTANCE).orElse(0.0)) + " m · " + (danger ? "step back" : "safe");
        rows.add(Ui.row("Explosion", text, tone));
        rows.add(Ui.meter((float) (left / values.get(LENGTH).orElse(5.0)), tone));
    }
}
