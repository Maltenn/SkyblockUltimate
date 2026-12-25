package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "dungeons.relics", islands = {"dungeon"})
public final class Relics implements Feature {
    private static final String ID = "dungeons.relics";
    public static final Setting<Boolean> BEAM = Setting.toggle(ID + ".beam", true);
    public static final Setting<Boolean> OUTLINE = Setting.toggle(ID + ".outline", true);
    public static final Setting<Boolean> TIMER = Setting.toggle(ID + ".timer", true);
    public static final Setting<Boolean> GUIDE_LINE = Setting.toggle(ID + ".guide_line", false);
    public static final Setting<Boolean> LINE = Setting.toggle(ID + ".line", true);
    public static final Setting<Boolean> BEST_SOUND = Setting.toggle(ID + ".best_sound", false);

    public static final Setting<Boolean> SPOTS = Setting.toggle(ID + ".spots", true);
    public static final Setting<Long> SPAWN_TICKS = Setting.wholeNumber(ID + ".spawn_ticks", 42, 0, 100).more();

    public static final ValueKey<Long> SPAWN = ValueKey.of("dungeon.relic_spawn_ticks", Long.class);
    public static final ValueKey<String> CURRENT = ValueKey.of("dungeon.relic_current", String.class);
    public static final ValueKey<Double> SECONDS = ValueKey.of("dungeon.relic_seconds", Double.class);
    public static final ValueKey<String> LAST = ValueKey.of("dungeon.relic_last", String.class);
    public static final ValueKey<Double> LAST_SECONDS = ValueKey.of("dungeon.relic_last_seconds", Double.class);
    public static final ValueKey<Double> LAST_TICKS = ValueKey.of("dungeon.relic_last_ticks", Double.class);
    public static final ValueKey<Double> BEST = ValueKey.of("dungeon.relic_best", Double.class);
    public static final ValueKey<Double> DELTA = ValueKey.of("dungeon.relic_delta", Double.class);

    private final RelicWatch watch = new RelicWatch();
    private final TickClock clock = new TickClock();
    private final RelicSpots spots = new RelicSpots();
    private final TickClock spotClock = new TickClock();
    private long spotsFrom, spotLeft;
    private Subscription spotTask;
    private WorldShapes.Handle spotMarks;
    private ValuePublisher<Long> spawn;
    private RunClock run = new RunClock();
    private boolean sampled;
    private FeatureContext context;
    private InstantSource time;
    private Settings settings;
    private Triggers triggers;
    private Alerts alerts;
    private RelicBook book;
    private WorldShapes.Handle marks;
    private ValuePublisher<String> current, last;
    private ValuePublisher<Double> seconds, lastSeconds, ticks, best, delta;
    private Subscription task;
    private long tenth = -1;
    private Vec3 feet;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        time = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        book = new RelicBook(context.service(Trackers.class).tracker(context.featureId()));
        marks = context.own(context.service(WorldShapes.class).add(List.of()));
        spotMarks = context.own(context.service(WorldShapes.class).add(List.of()));
        var values = context.service(Values.class);
        spawn = context.own(values.publish(SPAWN));
        current = context.own(values.publish(CURRENT));
        seconds = context.own(values.publish(SECONDS));
        last = context.own(values.publish(LAST));
        lastSeconds = context.own(values.publish(LAST_SECONDS));
        ticks = context.own(values.publish(LAST_TICKS));
        best = context.own(values.publish(BEST));
        delta = context.own(values.publish(DELTA));
        for (var setting : List.of(BEAM, OUTLINE, TIMER, GUIDE_LINE)) {
            context.own(settings.onChange(setting, ignored -> refresh(true)));
        }
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, m -> {
            // Inventory changes alone emit snapshots. Keep the pre-boss baseline.
            watch.clearCarry();
            clearRun();
        }));
        context.own(chat.on(context.featureId(), SplitCues.NECRON.cue(), m -> appear()));
        context.own(chat.on(context.featureId(), RelicSpots.PICKED, m -> {
            spots.picked(m.group("colour"));
            drawSpots();
        }));
        context.own(settings.onChange(SPOTS, ignored -> drawSpots()));
        context.own(chat.on(context.featureId(), SplitCues.END, m -> reset()));
        context.on(ProfileChanged.class, e -> reset());
        context.own(values.observe(SkyblockValues.SERVER, v -> {
            run = new RunClock();
            reset();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, v -> reset()));
        context.on(SidebarChanged.class, e -> sidebar());
        sidebar();
        context.on(ConnectionSample.class, sample -> {
            if (sample.fresh() && sampled) reset();
            sampled = true;
            if (RelicWatch.eligible(floor())) clock.accept(sample, time.millis());
            spotClock.accept(sample, time.millis());
        });
        context.on(ServerHeartbeat.class, beat -> {
            clock.accept(beat, time.millis());
            spotClock.accept(beat, time.millis());
        });
        context.on(InventorySnapshot.class, this::inventory);
        context.on(BlockUsed.class, use -> watch.use(use, clock));
    }

    private String floor() { return Objects.requireNonNullElse(run.floor(), ""); }

    private void sidebar() {
        // Learning M7 late confirms a carry that began before the sidebar arrived.
        boolean unknown = floor().isEmpty();
        if (run.update(DungeonText.lines(context.service(SkyblockState.class).sidebar()))
                && !(unknown && floor().equals("M7"))) reset();
    }

    private void stop() {
        if (task != null) task.close();
        task = null;
        feet = null;
        tenth = -1;
        marks.set(List.of());
        current.clear();
        seconds.clear();
    }

    private void clearLast() {
        last.clear();
        lastSeconds.clear();
        ticks.clear();
        best.clear();
        delta.clear();
    }

    private void reset() {
        watch.reset();
        clearRun();
    }

    private void clearRun() {
        clock.clear();
        spotClock.clear();
        spots.clear();
        drawSpots();
        stop();
        clearLast();
    }

    /** On M7 the relics appear a moment after Necron's last words, one beside each statue. */
    private void appear() {
        if (!"M7".equals(floor()) || spotTask != null) return;
        spotsFrom = time.millis();
        spotClock.since(spotsFrom, spotsFrom);
        spots.start(settings.get(SPAWN_TICKS));
        spotTask = context.scheduler().every(1, this::waitForRelics);
        spotLeft = spots.left();
        drawSpots();
    }

    private void waitForRelics() {
        spots.update(spotClock.since(spotsFrom, time.millis()).ticks());
        long left = spots.left();
        if (left == spotLeft && !spots.waiting().isEmpty()) return;
        spotLeft = left;
        drawSpots();
    }

    private void drawSpots() {
        if (spots.waiting().isEmpty()) {
            if (spotTask != null) spotTask.close();
            spotTask = null;
        }
        if (spotTask == null) {
            spotMarks.set(List.of());
            spawn.clear();
            return;
        }
        if (spotLeft > 0) spawn.set(spotLeft);
        else spawn.clear();
        var shapes = new ArrayList<Shape>();
        // The one in your hands comes first.
        if (settings.get(SPOTS) && watch.current() == null) {
            long tenths = (spotLeft + 1) / 2;
            for (var kind : spots.waiting()) {
                shapes.add(new Shape.Label(kind.spot.add(0, 2, 0), spotLeft == 0 ? kind.label
                        : kind.label + " · " + tenths / 10 + "." + tenths % 10 + "s", 0xFF000000 | kind.rgb, true, false));
            }
        }
        spotMarks.set(shapes);
    }

    private void inventory(InventorySnapshot snapshot) {
        var before = watch.current();
        long now = time.millis();
        var placed = watch.inventory(floor(), snapshot, now);
        var carry = watch.current();
        if (before == carry) return;
        if (carry != null) spots.picked(carry.kind());
        drawSpots();
        if (before != null) {
            stop();
            if (placed != null) finish(placed);
            else {
                clearLast();
                triggers.fire(Id.of("dungeon.relic_lost"), Map.of("relic", before.kind().id));
            }
        }
        if (carry != null) {
            clock.since(now, now);
            current.set(carry.kind().id);
            task = context.scheduler().every(1, () -> refresh(false));
            refresh(true);
            triggers.fire(Id.of("dungeon.relic_picked"), Map.of("relic", carry.kind().id));
        }
    }

    private void refresh(boolean redraw) {
        var carry = watch.current();
        if (carry == null) return;
        long elapsed = Math.max(0, time.millis() - carry.start()) / 100;
        if (elapsed != tenth) {
            tenth = elapsed;
            seconds.set(tenth / 10.0);
            redraw |= settings.get(TIMER);
        }
        Vec3 next = settings.get(GUIDE_LINE) ? context.service(PlayerPosition.class).feet().orElse(null) : null;
        if (feet == null ? next != null : next == null || feet.distanceTo(next) >= 0.25) {
            feet = next;
            redraw = true;
        }
        if (!redraw) return;
        var kind = carry.kind();
        var center = kind.block.center();
        int color = 0xFF000000 | kind.rgb;
        var shapes = new ArrayList<Shape>();
        if (settings.get(BEAM)) shapes.add(new Shape.Beam(center, color));
        if (settings.get(OUTLINE)) shapes.add(new Shape.Outline(kind.block, 0xC0000000 | kind.rgb, false, false));
        if (settings.get(TIMER)) {
            String label = kind.label + " · " + tenth / 10 + "." + tenth % 10 + "s";
            shapes.add(new Shape.Label(center.add(0, 1.3, 0), label, 0xFFFFFFFF, false, false));
        }
        if (feet != null) shapes.add(new Shape.Line(feet.add(0, 1.62, 0), center, color, false));
        marks.set(shapes);
    }

    private void finish(RelicWatch.Placement placement) {
        var carry = placement.carry();
        var kind = carry.kind();
        long ms = placement.millis();
        var result = book.record(kind, ms, carry.partial());
        double difference = result.previous() == 0 ? 0 : (ms - result.previous()) / 1000.0;
        last.set(kind.id);
        lastSeconds.set(ms / 1000.0);
        if (placement.ticks() == null) ticks.clear();
        else ticks.set(placement.ticks());
        if (result.best() == 0) best.clear();
        else best.set(result.best() / 1000.0);
        if (result.previous() == 0) delta.clear();
        else delta.set(difference);
        if (settings.get(LINE)) {
            String suffix = carry.partial() ? " · picked up earlier" : !result.recorded() ? ""
                    : result.previous() == 0 ? " · first"
                    : String.format(Locale.ROOT, " · %+.2fs", difference).replace('-', '−')
                            + (result.improved() ? ", new best" : " vs best");
            alerts.line(String.format(Locale.ROOT, "%s relic %.2fs", kind.label, ms / 1000.0) + suffix, 3);
        }
        if (result.improved() && settings.get(BEST_SOUND)) alerts.sound(Alerts.Sound.LEVEL_UP);
        triggers.fire(Id.of("dungeon.relic_placed"), Map.of("relic", kind.id, "seconds", ms / 1000.0,
                "ticks", placement.ticks() == null ? -1.0 : placement.ticks(), "best", result.best() / 1000.0,
                "delta", difference, "new_best", result.improved()));
    }
}
