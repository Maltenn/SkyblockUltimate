package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

/** Marks Floor Drops on Galatea, Torrhus Canyon and the Critter Safari from their sparkles, depth-tested only. */
@RegisterFeature(id = "foraging.floor_drops",
        islands = {"galatea", "foraging_2", "torrhus_canyon", "foraging_3", "safari"})
public final class FloorDrops implements Feature {
    private static final String PARTICLE = "minecraft:happy_villager";
    private static final String STRING = "minecraft:string";
    /** Item displays are read within 48 blocks. */
    private static final double SURE = 44;
    private static final String PREFIX = "foraging.floor_drops.";
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 32, 8, 48);
    public static final Setting<Long> LINGER_SECONDS = Setting.wholeNumber(PREFIX + "linger_seconds", 20, 5, 120);
    public static final Setting<Long> MIN_PARTICLES = Setting.wholeNumber(PREFIX + "min_particles", 1, 1, 5);
    /** Only mark sparkles with the three strings of a Floor Drop in them. */
    public static final Setting<Boolean> CONFIRM = Setting.toggle(PREFIX + "confirm", true);
    public static final Setting<Boolean> LABEL = Setting.toggle(PREFIX + "label", true);
    public static final Setting<String> COLOR = Setting.text(PREFIX + "color", "");
    public static final ValueKey<Long> NEARBY = ValueKey.of("foraging.floor_drops_nearby", Long.class);
    public static final ValueKey<Double> DISTANCE = ValueKey.of("foraging.floor_drop_distance", Double.class);
    public static final ValueKey<Long> FOUND = ValueKey.of("foraging.floor_drops_found_session", Long.class);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("foraging.floor_drops_available", Boolean.class);

    private FloorDropSpots spots;
    private PlayerPosition player;
    private Settings settings;
    private Triggers triggers;
    private Scheduler scheduler;
    private InstantSource clock;
    private Mobs mobs;
    private final Set<Vec3> announced = new HashSet<>();
    private Subscription timer, need, watch;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> nearby;
    private ValuePublisher<Double> distance;
    private ValuePublisher<Long> found;
    private long pickups;
    private int color;

    @Override
    public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        nearby = context.own(values.publish(NEARBY));
        distance = context.own(values.publish(DISTANCE));
        found = context.own(values.publish(FOUND));
        found.set(0L);
        var particles = context.service(Particles.class);
        boolean available = particles.available();
        context.own(values.publish(AVAILABLE)).set(available);
        if (!available) return;

        player = context.service(PlayerPosition.class);
        settings = context.service(Settings.class);
        mobs = context.service(Mobs.class);
        triggers = context.service(Triggers.class);
        scheduler = context.scheduler();
        clock = context.service(InstantSource.class);
        spots = new FloorDropSpots(settings.get(MIN_PARTICLES).intValue());
        color = parseColor(settings.get(COLOR));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own(this::stop);
        context.on(MobsUpdated.class, ignored -> displays());
        context.own(settings.onChange(CONFIRM, ignored -> {
            demand();
            refresh();
        }));
        context.own(particles.watch(Set.of(PARTICLE)));
        context.on(ParticleSeen.class, this::particle);
        context.on(BlockUsed.class, event -> remove(event.position()));
        context.on(BlockBroken.class, event -> remove(event.position()));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), ShardLines.FLOOR, match -> {
            player.feet().ifPresent(feet -> spots.removeNearest(feet, 4));
            found.set(++pickups);
            refresh();
            triggers.fire(Id.of("foraging.floor_drop_found"), Map.of("shard", match.group("name")));
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            spots.clear();
            refresh();
        }));
        context.own(settings.onChange(MIN_PARTICLES, n -> {
            spots = new FloorDropSpots(n.intValue());
            refresh();
        }));
        context.own(settings.onChange(COLOR, text -> {
            color = parseColor(text);
            refresh();
        }));
        context.own(settings.onChange(LABEL, ignored -> refresh()));
        context.own(settings.onChange(RANGE, ignored -> refresh()));
        context.own(settings.onChange(LINGER_SECONDS, ignored -> refresh()));
    }

    private static int parseColor(String text) {
        String hex = text.strip();
        return hex.matches("[a-fA-F0-9]{6}") ? 0xFF000000 | Integer.parseInt(hex, 16) : 0xFFFFB454;
    }

    private long lingerMs() { return settings.get(LINGER_SECONDS) * 1000; }

    private static double rounded(double d) { return Math.round(d * 10) / 10.0; }

    private void particle(ParticleSeen event) {
        if (!PARTICLE.equals(event.type())) return;
        var confirmed = spots.offer(event.position(), event.atMillis(), lingerMs());
        if (!spots.empty() && timer == null) timer = scheduler.every(10, this::refresh);
        demand();
        if (confirmed.isPresent()) refresh();
    }

    private void announce(FloorDropSpots.Spot spot) {
        var fields = new HashMap<String, Object>();
        fields.put("x", (long) spot.x());
        fields.put("y", (long) spot.y());
        fields.put("z", (long) spot.z());
        player.feet().ifPresent(feet -> fields.put("distance", rounded(spot.centre().distanceTo(feet))));
        triggers.fire(Id.of("foraging.floor_drop_seen"), fields);
    }

    /** Whether marks wait for the displays. Without them the sparkles have to do. */
    private boolean confirming() { return settings.get(CONFIRM) && mobs.shownItemsAvailable(); }

    /** The displays are only read while there is a sparkle to check. */
    private void demand() {
        boolean wanted = confirming() && !spots.empty();
        if (wanted == (need != null)) return;
        if (wanted) {
            need = mobs.need();
            watch = mobs.watchShown(Set.of(STRING));
        } else {
            watch.close();
            need.close();
            need = watch = null;
        }
    }

    private void displays() {
        if (need == null) return;
        var feet = player.feet().or(mobs::player);
        if (feet.isEmpty()) return;
        var strings = mobs.shownItems().stream().filter(item -> STRING.equals(item.item())).map(ShownItem::position).toList();
        if (spots.displays(strings, feet.get(), SURE, clock.millis())) refresh();
    }

    private void remove(Vec3 block) {
        if (spots.removeAt((int) block.x(), (int) block.y(), (int) block.z())) refresh();
    }

    private void stop() {
        stopTimer();
        if (need == null) return;
        watch.close();
        need.close();
        need = watch = null;
    }

    private void stopTimer() {
        if (timer != null) timer.close();
        timer = null;
    }

    private void refresh() {
        var live = spots.live(clock.millis(), lingerMs(), confirming());
        if (spots.empty()) stopTimer();
        demand();
        var corners = new HashSet<Vec3>();
        for (var spot : live) {
            corners.add(spot.corner());
            if (announced.add(spot.corner())) announce(spot);
        }
        announced.retainAll(corners);
        var feet = player.feet();
        var marks = new ArrayList<Shape>();
        long count = 0;
        double closest = Double.POSITIVE_INFINITY;
        if (feet.isPresent()) {
            long range = settings.get(RANGE);
            boolean label = settings.get(LABEL);
            for (var spot : live) {
                Vec3 centre = spot.centre();
                double d = centre.distanceTo(feet.get());
                if (d > range) continue;
                count++;
                closest = Math.min(closest, d);
                marks.add(new Shape.Outline(Box.block(spot.x(), spot.y(), spot.z()).grow(0.002),
                        0x55000000 | (color & 0xFFFFFF), true, false));
                if (label) marks.add(new Shape.Label(centre.add(0, 1, 0), "Floor Drop", color, false, true));
            }
        }
        shapes.set(marks);
        if (count == 0) {
            nearby.clear();
            distance.clear();
        } else {
            nearby.set(count);
            distance.set(rounded(closest));
        }
    }
}
