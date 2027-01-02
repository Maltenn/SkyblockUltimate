package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "foraging.throwing_axe", islands = {"hub", "foraging_1", "the_park", "foraging_2", "galatea", "foraging_3", "torrhus_canyon"})
public final class ThrowingAxe implements Feature {
    private static final String ID = "foraging.throwing_axe";
    /** From the eyes to the middle of a block that a swing still reaches. */
    private static final double REACH = 5;
    private static final int SURE = 0xCC5AC8FA, MAYBE = 0x99FFC65A, FLYING = 0xCC9B7BFF, BOTH = 0xCCF25155;

    public static final Setting<Boolean> PREDICT = Setting.toggle(ID + ".predict", true);
    public static final Setting<Boolean> SWING = Setting.toggle(ID + ".swing", false);
    public static final Setting<Boolean> THROWN = Setting.toggle(ID + ".thrown", true);
    public static final Setting<Boolean> OVERLAP = Setting.toggle(ID + ".overlap", true);
    public static final Setting<Boolean> LABEL = Setting.toggle(ID + ".label", true);
    public static final Setting<String> ON_COOLDOWN = Setting.choice(ID + ".on_cooldown", "dim", "dim", "hide", "show").onlyIf(PREDICT);
    public static final Setting<Long> RANGE = Setting.wholeNumber(ID + ".range", 50, 10, 50);
    public static final Setting<Long> MIN_DISTANCE = Setting.wholeNumber(ID + ".min_distance", 5, 0, 20);
    public static final Setting<Long> THROWN_SECONDS = Setting.wholeNumber(ID + ".thrown_seconds", 6, 2, 15).onlyIf(THROWN);
    public static final Setting<Long> MAX_MARKS = Setting.wholeNumber(ID + ".max_marks", 36, 8, 64);

    public static final ValueKey<String> TREE = ValueKey.of(ID + "_tree", String.class);
    public static final ValueKey<Double> DISTANCE = ValueKey.of(ID + "_distance", Double.class);
    public static final ValueKey<Double> PREDICTED = ValueKey.of(ID + "_predicted", Double.class);
    public static final ValueKey<Long> MARKED = ValueKey.of(ID + "_marked", Long.class);
    public static final ValueKey<Long> OVERLAP_COUNT = ValueKey.of(ID + "_overlap", Long.class);
    public static final ValueKey<Boolean> READY = ValueKey.of(ID + "_ready", Boolean.class);
    public static final ValueKey<Double> FACTOR = ValueKey.of(ID + "_factor", Double.class);
    public static final ValueKey<Long> THROWS_SESSION = ValueKey.of(ID + "_throws_session", Long.class);
    public static final ValueKey<Double> LAST_PREDICTED = ValueKey.of(ID + "_last_predicted", Double.class);
    public static final ValueKey<Double> LAST_ACTUAL = ValueKey.of(ID + "_last_actual", Double.class);
    public static final ValueKey<Long> ACCURACY = ValueKey.of(ID + "_accuracy", Long.class);

    private ValuePublisher<String> tree;
    private ValuePublisher<Double> distance;
    private ValuePublisher<Double> predicted;
    private ValuePublisher<Long> marked;
    private ValuePublisher<Long> overlap;
    private ValuePublisher<Boolean> ready;
    private ValuePublisher<Double> factor;
    private ValuePublisher<Long> throwsSession;
    private ValuePublisher<Double> lastPredicted;
    private ValuePublisher<Double> lastActual;
    private ValuePublisher<Long> accuracy;
    private final AxeThrows shots = new AxeThrows();
    private Values values;
    private Settings settings;
    private Triggers triggers;
    private Tracker tracker;
    private InstantSource clock;
    private PlayerPosition player;
    private VisibleBlocks world;
    private WorldShapes.Handle shapes;
    private List<Shape> drawn = List.of();
    private BlockChanges changes;
    private Particles particles;
    private Subscription blocks, trail;
    private String profile, item, island;
    private long tick, sampled = -20;
    /** Whether the held axe is thrown at all here, and whether the marks are for a swing. */
    private boolean dirty, wasReady, throwing, swinging;
    private Vec3 eye, direction;
    private AxeSight.Hit hit;
    private AxeCut cut;
    private List<Vec3> marks = List.of();
    private double meters;
    /** For when the Sweep card is switched off: the size of the cut needs it all the same. */
    private Optional<Double> tabSweep = Optional.empty();

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(Id.of("foraging_throwing_axe"));
        clock = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        world = context.service(VisibleBlocks.class);
        changes = context.service(BlockChanges.class);
        particles = context.service(Particles.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        tree = context.own(values.publish(TREE));
        distance = context.own(values.publish(DISTANCE));
        predicted = context.own(values.publish(PREDICTED));
        marked = context.own(values.publish(MARKED));
        overlap = context.own(values.publish(OVERLAP_COUNT));
        ready = context.own(values.publish(READY));
        factor = context.own(values.publish(FACTOR));
        throwsSession = context.own(values.publish(THROWS_SESSION));
        lastPredicted = context.own(values.publish(LAST_PREDICTED));
        lastActual = context.own(values.publish(LAST_ACTUAL));
        accuracy = context.own(values.publish(ACCURACY));
        context.own((Subscription) this::release);
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> held()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> travel()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> travel()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> profile()));
        context.own(values.observe(SweepStats.SWEEP, ignored -> dirty = true));
        for (var key : List.of(SweepStats.EXPECTED_FIG, SweepStats.EXPECTED_MANGROVE, SweepStats.EXPECTED_HELIX)) {
            context.own(values.observe(key, ignored -> draw()));
        }
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equals("Stats")) event.widget().flatMap(SweepStats::read).ifPresent(this::sweep);
        });
        context.service(SkyblockState.class).tabList().widget("Stats").flatMap(SweepStats::read).ifPresent(this::sweep);
        context.own(values.observe(AbilityCooldowns.COOLDOWNS, ignored -> draw()));
        for (Setting<?> setting : List.of(PREDICT, SWING, THROWN, OVERLAP, LABEL, ON_COOLDOWN, RANGE,
                MIN_DISTANCE, THROWN_SECONDS, MAX_MARKS)) {
            context.own(settings.onChange(setting, ignored -> configure(setting)));
        }
        // Capture before everyday.cooldowns can start the timer for this same click.
        context.on(ItemUsed.class, EventPriority.EARLY, this::used);
        context.on(ParticleSent.class, event -> {
            if (trail != null) shots.particle(event).ifPresent(this::confirmed);
        });
        context.on(BlockChanged.class, this::changed);
        context.own(triggers.listen(Id.of("foraging.sweep_swing"), this::swing));
        context.own(tracker.onReset(() -> throwsSession.set((long) tracker.session("throws"))));
        profile();
        context.scheduler().every(1, this::update);
    }

    private void sweep(double read) {
        if (tabSweep.equals(Optional.of(read))) return;
        tabSweep = Optional.of(read);
        if (values.get(SweepStats.SWEEP).isEmpty()) draw();
    }

    private void profile() {
        profile = values.get(SkyblockValues.PROFILE_ID).orElse(null);
        shots.restore(profile == null ? "" : tracker.label("samples").orElse(""));
        factor.set(shots.factor());
        throwsSession.set((long) tracker.session("throws"));
        lastActual.clear();
        lastPredicted.clear();
        score();
        travel();
    }

    private void score() {
        double results = tracker.session("results");
        if (results >= 3) accuracy.set(Math.round(100.0 * tracker.session("correct") / results));
        else accuracy.clear();
    }

    private void travel() {
        shots.clear();
        island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        held();
    }

    private void held() {
        var axe = values.get(SkyblockValues.HELD_ITEM).orElse(null);
        throwing = axe != null && settings.get(PREDICT) && AxeTrees.axe(axe) && switch (island) {
            case "the_park", "galatea", "torrhus_canyon" -> true;
            default -> false;
        };
        boolean chops = axe != null && settings.get(SWING) && !island.isEmpty()
                && (AxeTrees.CHOPPERS.contains(axe.id()) || AxeTrees.axe(axe));
        item = throwing || chops ? axe.id() : null;
        dirty = true;
        hit = null;
        if (item == null) {
            release();
            shots.clear();
        } else {
            if (blocks == null) blocks = changes.watch(AxeTrees.LOGS);
            watchTrail();
        }
        draw();
    }

    // A single context-owned closer releases whichever short-lived watches are current.
    private void release() {
        if (blocks != null) blocks.close();
        if (trail != null) trail.close();
        blocks = trail = null;
    }

    private void watchTrail() {
        if (!throwing || !settings.get(THROWN)) {
            if (trail != null) trail.close();
            trail = null;
            shots.clear();
        } else if (trail == null && particles.sentAvailable()) {
            trail = particles.watchSent(Set.of(AxeThrows.TRAIL));
        }
    }

    private void configure(Setting<?> setting) {
        if (setting == PREDICT || setting == SWING) held();
        else if (item != null) {
            if (setting == THROWN) watchTrail();
            if (setting == RANGE || setting == MAX_MARKS) {
                hit = null;
                dirty = true;
            }
            shots.expire(clock.millis(), settings.get(THROWN_SECONDS));
            draw();
        }
    }

    private boolean available(long now) {
        return values.get(AbilityCooldowns.COOLDOWNS).flatMap(c -> c.forItem(item))
                .map(e -> e.readyMillis() <= now).orElseGet(() -> shots.ready(now));
    }

    private void update() {
        if (item == null) return;
        tick++;
        long now = clock.millis();
        boolean redraw = shots.expire(now, settings.get(THROWN_SECONDS)) || available(now) != wasReady;
        var feet = player.feet();
        var look = player.look();
        if (feet.isEmpty() || look.isEmpty() || !world.available()) {
            hit = null;
            dirty = true;
            if (redraw || !marks.isEmpty()) draw();
            return;
        }
        if (tick - sampled >= 2) {
            Vec3 origin = feet.get().add(0, 1.62, 0);
            Vec3 aim = AxeFlight.direction(look.get());
            if (dirty || tick - sampled >= 20 || origin.distanceTo(eye) >= .1
                    || aim.distanceTo(direction) >= 2 * Math.sin(Math.toRadians(.2))) {
                sampled = tick;
                dirty = false;
                eye = origin;
                direction = aim;
                var path = AxeFlight.blocks(eye, aim, throwing ? settings.get(RANGE) : 6);
                hit = new AxeSight(world).find(island, path, settings.get(MAX_MARKS).intValue()).orElse(null);
                if (hit != null) meters = eye.distanceTo(hit.position().add(.5, .5, .5));
                redraw = true;
            }
        }
        if (redraw) draw();
    }

    private void used(ItemUsed event) {
        if (marks.isEmpty() || swinging || !settings.get(THROWN) || !event.item().id().equals(item)
                || !available(event.atMillis())) return;
        var path = AxeFlight.trace(event.eye(), event.look(), 5).points();
        shots.open(new AxeThrows.Shot(event.atMillis(), path.subList(0, Math.min(13, path.size())), Set.copyOf(marks),
                hit.kind(), cut.predicted(), rounded(), shots.overlap(marks)));
    }

    private void changed(BlockChanged event) {
        if (item == null) return;
        if (hit != null && hit.position().distanceTo(event.position()) <= 12) dirty = true;
        boolean affected = shots.logs().contains(event.position()) || marks.contains(event.position());
        if (hit != null && hit.logs().contains(event.position())) {
            hit = hit.position().equals(event.position()) ? null : new AxeSight.Hit(hit.kind(),
                    hit.logs().stream().filter(p -> !p.equals(event.position())).toList());
        }
        var confirmed = shots.changed(event);
        if (confirmed.isPresent()) confirmed(confirmed.get());
        else if (affected) draw();
    }

    private void confirmed(AxeThrows.Shot shot) {
        tracker.add("throws", 1);
        throwsSession.set((long) tracker.session("throws"));
        draw();
        triggers.fire(Id.of(ID + "_thrown"), Map.of("tree", shot.tree(), "predicted", prediction(shot),
                "distance", shot.distance(), "overlap", shot.overlap()));
    }

    private static Object prediction(AxeThrows.Shot shot) {
        return shot.predicted() == null ? "?" : shot.predicted();
    }

    private void swing(Map<String, Object> fields) {
        if (item == null || !(fields.get("logs") instanceof Number logs)) return;
        shots.swing(clock.millis(), String.valueOf(fields.get("penalty")), logs.doubleValue(),
                values.get(SweepStats.LOGS_BASE).orElse(0.0)).ifPresent(result -> {
            var shot = result.shot();
            if (result.newlyConfirmed()) confirmed(shot);
            lastActual.set(result.actual());
            if (shot.predicted() != null) {
                lastPredicted.set(shot.predicted());
                tracker.add("results", 1);
                if (Math.abs(shot.predicted() - result.actual()) <= 1) tracker.add("correct", 1);
                score();
            } else lastPredicted.clear();
            factor.set(shots.factor());
            if (profile != null) tracker.setLabel("samples", shots.save());
            draw();
            triggers.fire(Id.of(ID + "_result"), Map.of("tree", shot.tree(), "predicted", prediction(shot),
                    "actual", result.actual(), "factor", shots.factor()));
        });
    }

    private double rounded() { return Math.round(meters * 10) / 10.0; }

    private void draw() {
        var next = new ArrayList<Shape>();
        wasReady = item != null && available(clock.millis());
        String cooldown = settings.get(ON_COOLDOWN);
        swinging = hit != null && settings.get(SWING) && meters <= REACH;
        if (hit == null || !swinging && (!throwing || meters < settings.get(MIN_DISTANCE)
                || !wasReady && cooldown.equals("hide"))) {
            marks = List.of();
            tree.clear();
            distance.clear();
            predicted.clear();
            marked.clear();
            overlap.clear();
            ready.clear();
        } else {
            var expected = switch (hit.kind()) {
                case "fig" -> values.get(SweepStats.EXPECTED_FIG);
                case "mangrove" -> values.get(SweepStats.EXPECTED_MANGROVE);
                case "helix" -> values.get(SweepStats.EXPECTED_HELIX);
                default -> Optional.<Double>empty();
            };
            cut = AxeCut.estimate(hit.kind(), expected, values.get(SweepStats.SWEEP).or(() -> tabSweep),
                    swinging ? 1 : shots.factor());
            marks = hit.logs().subList(0, Math.min(hit.logs().size(), cut.sure() + cut.maybe()));
            tree.set(hit.kind());
            distance.set(rounded());
            if (cut.predicted() == null) predicted.clear();
            else predicted.set(cut.predicted());
            marked.set((long) marks.size());
            overlap.set(shots.overlap(marks));
            ready.set(wasReady);
            for (int i = 0; i < marks.size(); i++) {
                Vec3 p = marks.get(i);
                if (shots.logs().contains(p)) continue;
                int color = i < cut.sure() ? SURE : MAYBE;
                if (!swinging && !wasReady && cooldown.equals("dim")) color = (color & 0xFFFFFF) | 0x55000000;
                next.add(outline(p, color));
            }
            if (settings.get(LABEL)) next.add(new Shape.Label(hit.position().add(.5, 1.6, .5),
                    cut.label(), SURE, false, false));
        }
        for (Vec3 p : shots.logs()) {
            next.add(outline(p, settings.get(OVERLAP) && marks.contains(p) ? BOTH : FLYING));
        }
        if (!next.equals(drawn)) {
            drawn = List.copyOf(next);
            shapes.set(drawn);
        }
    }

    private static Shape outline(Vec3 p, int color) {
        return new Shape.Outline(new Box(p, p.add(1, 1, 1)).grow(-.01), color, color == BOTH, false);
    }
}
