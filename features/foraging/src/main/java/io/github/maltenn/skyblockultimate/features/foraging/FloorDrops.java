package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

/**
 * Marks Floor Drops on Galatea, Torrhus Canyon and the Critter Safari from their sparkles, depth-tested only. After a
 * pickup on the Safari a line leads on to places where drops can lie.
 */
@RegisterFeature(id = "foraging.floor_drops",
        islands = {"galatea", "foraging_2", "torrhus_canyon", "foraging_3", "safari"})
public final class FloorDrops implements Feature {
    private static final String PARTICLE = "minecraft:happy_villager";
    private static final String STRING = "minecraft:string";
    private static final String SAFARI = "safari";
    private static final double EYES = 1.62;
    /** Item displays are read within 48 blocks. */
    private static final double SURE = 44;
    private static final String PREFIX = "foraging.floor_drops.";
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 32, 8, 48);
    public static final Setting<Long> LINGER_SECONDS = Setting.wholeNumber(PREFIX + "linger_seconds", 20, 5, 120);
    public static final Setting<Long> MIN_PARTICLES = Setting.wholeNumber(PREFIX + "min_particles", 1, 1, 5);
    /** Only mark sparkles with the three strings of a Floor Drop in them. */
    public static final Setting<Boolean> CONFIRM = Setting.toggle(PREFIX + "confirm", true);
    /** The outline says enough: names only for who wants them (Marc, 2026-12-30). */
    public static final Setting<String> MARK = MarkStyle.seen(PREFIX + "mark", MarkStyle.OUTLINE);
    /** After a pickup on the Safari, lead to places where drops can lie. */
    public static final Setting<Boolean> PLACES = Setting.toggle(PREFIX + "places", true);
    public static final Setting<String> COLOR = Setting.color(PREFIX + "color", "FFFFB454");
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
    private Values values;
    private VisibleBlocks blocks;
    private FloorDropTour tour;
    private GuideLines.Line ground;
    private Subscription touring;
    /** The line to the next place, and the sign over it. */
    private WorldShapes.Handle path, sign;
    private WalkedPaths.Route way = WalkedPaths.Route.NONE;
    private Vec3 led;
    /** Marked drops the player has had in sight. They come before any place, until they are gone or out of range. */
    private final Set<Vec3> sighted = new HashSet<>();
    private final Set<Vec3> announced = new HashSet<>();
    private Subscription timer, need, watch;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> nearby;
    private ValuePublisher<Double> distance;
    private ValuePublisher<Long> found;
    /** "This session" runs until the game closes, and every warp starts the feature again. */
    private static final AcrossWarps<long[]> COUNTS = new AcrossWarps<>(() -> new long[1]);
    private long[] pickups;
    private int color;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        nearby = context.own(values.publish(NEARBY));
        distance = context.own(values.publish(DISTANCE));
        found = context.own(values.publish(FOUND));
        pickups = COUNTS.of(values);
        found.set(pickups[0]);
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
        blocks = context.service(VisibleBlocks.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        path = context.own(context.service(WorldShapes.class).add(List.of()));
        path.category(MarkerLook.ROUTE);
        sign = context.own(context.service(WorldShapes.class).add(List.of()));
        sign.style(MARK);
        tour = new FloorDropTour(context.service(WalkedPaths.class));
        ground = context.own(context.service(GuideLines.class).join(context.featureId(),
                GuideLines.Rank.STARTED, this::guide));
        context.own(this::stop);
        context.on(MobsUpdated.class, ignored -> displays());
        context.on(FeatureKeyPressed.class, key -> {
            if (!key.feature().equals(context.featureId()) || touring == null || led == null || ground.waits()) return;
            tour.skip();
            guide();
        });
        context.own(settings.onChange(CONFIRM, ignored -> {
            demand();
            refresh();
        }));
        context.own(particles.watch(Set.of(PARTICLE)));
        context.on(ParticleSeen.class, this::particle);
        context.on(BlockUsed.class, event -> remove(event.position()));
        context.on(BlockMined.class, event -> remove(event.position()));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), ShardLines.FLOOR, match -> {
            player.feet().ifPresent(feet -> spots.removeNearest(feet, 4));
            found.set(++pickups[0]);
            refresh();
            triggers.fire(Id.of("foraging.floor_drop_found"), Map.of("shard", match.group("name")));
            if (!Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals(SAFARI)) return;
            tour.pickedUp(player.feet().orElse(null), clock.millis());
            guide();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            spots.clear();
            leave();
            refresh();
        }));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> leave()));
        context.own(context.service(ModCommands.class).add(context.featureId(), "drops", this::command));
        context.own(settings.onChange(PLACES, ignored -> guide()));
        context.own(settings.onChange(MIN_PARTICLES, n -> {
            spots = new FloorDropSpots(n.intValue());
            refresh();
        }));
        context.own(settings.onChange(COLOR, text -> {
            color = parseColor(text);
            refresh();
            lead(null, WalkedPaths.Route.NONE);
            guide();
        }));
        context.own(settings.onChange(RANGE, ignored -> refresh()));
        context.own(settings.onChange(LINGER_SECONDS, ignored -> refresh()));
    }

    private static int parseColor(String text) {
        return 0xFF000000 | ColorCode.of(text, COLOR);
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

    private String command(String input) {
        if (input.strip().equalsIgnoreCase("stop")) {
            leave();
            return "Tour stopped";
        }
        if (!Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals(SAFARI)) return "Only on the Critter Safari";
        if (!settings.get(PLACES)) return "Turn on \"Lead to places to look at\" first";
        tour.start(clock.millis());
        guide();
        return tour.left() + " " + Plural.of(tour.left(), "place") + " to look at · /sbu drops stop";
    }

    /** Another visit: the places are open again, and nobody asked for them yet. */
    private void leave() {
        tour.reset();
        sighted.clear();
        guide();
    }

    /** Every 10 ticks from a pickup until the player has not found one for a while, also while they stand still. */
    private void guide() {
        boolean wanted = settings.get(PLACES) && tour.wanted(clock.millis());
        if (wanted && touring == null) touring = scheduler.every(10, this::guide);
        if (!wanted) stopTouring();
        var here = player.feet();
        if (!wanted || here.isEmpty()) {
            ground.rest();
            lead(null, WalkedPaths.Route.NONE);
            return;
        }
        Vec3 feet = here.get();
        tour.check(feet, place -> sees(feet, place.add(0, EYES, 0)));
        boolean waits = ground.waits();
        if (waits) tour.pause(feet);
        // A drop in sight is part of the tour: the line stays ours meanwhile.
        if (yields(feet) || waits) {
            lead(null, WalkedPaths.Route.NONE);
            return;
        }
        Vec3 next = tour.next(feet);
        var found = next == null ? WalkedPaths.Route.NONE : tour.follow(feet);
        ground.lead(!found.isEmpty());
        lead(next, found);
    }

    /** A drop in sight comes first, and so does what else needs the player's eyes. */
    private boolean yields(Vec3 feet) {
        var marked = new HashSet<Vec3>();
        for (var spot : spots.live(clock.millis(), lingerMs(), confirming())) {
            if (spot.centre().distanceTo(feet) > settings.get(RANGE)) continue;
            marked.add(spot.corner());
            if (!sighted.contains(spot.corner()) && sees(feet, spot.centre())) sighted.add(spot.corner());
        }
        sighted.retainAll(marked);
        return !sighted.isEmpty() || values.get(SafariHelper.HIDEYHO_SEARCHING).orElse(false)
                || values.get(CapsuleHelper.STATE).filter("catching"::equals).isPresent();
    }

    /** Whether nothing stands in between, or it cannot be told. The block of the point itself does not count. */
    private boolean sees(Vec3 feet, Vec3 point) {
        return blocks.pathHit(List.of(feet.add(0, EYES, 0), point)).filter(hit -> !hit.block().equals(
                new Vec3(Math.floor(point.x()), Math.floor(point.y()), Math.floor(point.z())))).isEmpty();
    }

    /** Only a line and a sign: a box would say that a drop lies there. Without a known way there is neither. */
    private void lead(Vec3 place, WalkedPaths.Route next) {
        Vec3 shown = next.isEmpty() ? null : place;
        if (next != way) {
            way = next;
            path.set(ParkQuests.line(next, color));
        }
        if (Objects.equals(shown, led)) return;
        led = shown;
        sign.set(shown == null ? List.of()
                : List.of(new Shape.Label(shown.add(0, 2, 0), "Look for drops", color, false, true)));
    }

    private void stopTouring() {
        if (touring != null) touring.close();
        touring = null;
    }

    private void stop() {
        stopTimer();
        stopTouring();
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
            for (var spot : live) {
                Vec3 centre = spot.centre();
                double d = centre.distanceTo(feet.get());
                if (d > range) continue;
                count++;
                closest = Math.min(closest, d);
                marks.add(new Shape.Outline(Box.block(spot.x(), spot.y(), spot.z()).grow(0.002),
                        0x55000000 | (color & 0xFFFFFF), true, false));
                marks.add(new Shape.Label(centre.add(0, 1, 0), "Floor Drop", color, false, true));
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
