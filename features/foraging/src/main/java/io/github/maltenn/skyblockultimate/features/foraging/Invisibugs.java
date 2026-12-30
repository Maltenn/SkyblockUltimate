package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;

@RegisterFeature(id = "foraging.invisibug", islands = {"galatea", "foraging_2"},
        rating = RulesRating.GREY, enabledByDefault = false)
public final class Invisibugs implements Feature {
    private static final String PARTICLE = "minecraft:crit"; // Unverified on Galatea.
    private static final Set<String> TYPES = Set.of("minecraft:player", "minecraft:frog", "minecraft:tadpole",
            "minecraft:panda", "minecraft:axolotl", "minecraft:turtle", "minecraft:cod", "minecraft:salmon",
            "minecraft:tropical_fish", "minecraft:shulker", "minecraft:bat");
    private static final String PREFIX = "foraging.invisibug.";
    /** Sparkles required in two seconds. Does nothing when particle capture is unavailable. */
    public static final Setting<Long> MIN_PARTICLES = Setting.wholeNumber(PREFIX + "min_particles", 3, 1, 10);
    /** Show the name and distance at confirmed trails. */
    public static final Setting<Boolean> LABELS = Setting.toggle(PREFIX + "labels", true);
    /** Announce confirmed trails locally. */
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "alert", false);
    /** Ping with trail alerts. */
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false).onlyIf(ALERT);
    /** Sparkle marker colour in RRGGBB. */
    public static final Setting<String> COLOR = Setting.color(PREFIX + "color", "FFBB9AF7");
    public static final ValueKey<Long> NEARBY = ValueKey.of("foraging.invisibugs_nearby", Long.class);
    public static final ValueKey<Double> DISTANCE = ValueKey.of("foraging.invisibug_nearest_distance", Double.class);

    private BugTrail trails;
    private Mobs mobs;
    private PlayerPosition player;
    private Particles particles;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Scheduler scheduler;
    private InstantSource clock;
    private Subscription timer;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> nearby;
    private ValuePublisher<Double> distance;
    private final List<Box> boxes = new ArrayList<>();
    private boolean stale = true;
    private List<Vec3> tags = List.of();
    private List<Vec3> heads = List.of();
    private long lastAlert = -10_000;
    private int color;

    @Override
    public void activate(FeatureContext context) {
        particles = context.service(Particles.class);
        if (!particles.available()) return;
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        scheduler = context.scheduler();
        clock = context.service(InstantSource.class);
        context.own(mobs.need());
        context.own(mobs.watchBodies(TYPES));
        context.own(particles.watch(Set.of(PARTICLE)));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        var values = context.service(Values.class);
        nearby = context.own(values.publish(NEARBY));
        distance = context.own(values.publish(DISTANCE));
        trails = new BugTrail(settings.get(MIN_PARTICLES).intValue());
        context.own(this::stopTimer);
        context.own(settings.onChange(MIN_PARTICLES, n -> {
            trails = new BugTrail(n.intValue());
            refresh();
        }));
        color = parseColor(settings.get(COLOR));
        context.own(settings.onChange(COLOR, text -> {
            color = parseColor(text);
            refresh();
        }));
        context.own(settings.onChange(LABELS, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            trails.clear();
            refresh();
        }));
        context.on(MobsUpdated.class, ignored -> stale = true);
        context.on(ParticleSeen.class, this::particle);
    }

    /** Mobs come five times a second and most of them see no particle, so they are looked at with the first one. */
    private void read() {
        if (!stale) return;
        stale = false;
        boxes.clear();
        for (var mob : mobs.nearby()) mob.box().ifPresent(boxes::add);
        for (var body : mobs.bodies()) boxes.add(body.box());
        tags = mobs.nameTags().stream().map(NameTag::position).toList();
        heads = mobs.heads().stream().map(HeadStand::position).toList();
    }

    private void particle(ParticleSeen event) {
        if (!PARTICLE.equals(event.type()) || !particles.available()) return;
        var point = event.position();
        var self = mobs.player().or(player::feet);
        if (self.isEmpty()) return;
        read();
        var confirmed = trails.offer(point, event.atMillis(), () -> BugFilter.blocked(point, boxes, tags, heads, self));
        if (!trails.empty() && timer == null) timer = scheduler.every(2, this::refresh);
        if (confirmed.isEmpty()) return;
        double d = point.distanceTo(self.get());
        triggers.fire(Id.of("foraging.invisibug_seen"), Map.of("x", (long) Math.floor(point.x()),
                "y", (long) Math.floor(point.y()), "z", (long) Math.floor(point.z()), "distance", rounded(d)));
        if (settings.get(ALERT) && event.atMillis() - lastAlert >= 10_000) {
            lastAlert = event.atMillis();
            alerts.asked("Invisibug · " + Math.round(d) + " m", 2);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        }
        refresh();
    }

    private static double rounded(double d) { return Math.round(d * 10) / 10.0; }

    private void stopTimer() {
        if (timer != null) timer.close();
        timer = null;
    }

    private static int parseColor(String text) {
        return 0xFF000000 | ColorCode.of(text, COLOR);
    }

    private void refresh() {
        if (!particles.available()) trails.clear();
        var live = trails.confirmed(clock.millis());
        if (trails.empty()) stopTimer();
        if (live.isEmpty()) {
            nearby.clear();
            distance.clear();
            shapes.set(List.of());
            return;
        }
        var marks = new ArrayList<Shape>();
        for (var trail : live) {
            Vec3 centre = trail.centre();
            marks.add(new Shape.Outline(Box.around(centre.add(0, -.25, 0), .5, .5),
                    0x66000000 | (color & 0xFFFFFF), true, false));
            if (settings.get(LABELS)) {
                marks.add(new Shape.Label(centre.add(0, .6, 0), "Invisibug", color, false, true));
            }
        }
        shapes.set(marks);
        nearby.set((long) live.size());
        player.feet().or(mobs::player).ifPresentOrElse(feet -> distance.set(rounded(live.stream()
                .mapToDouble(t -> t.centre().distanceTo(feet)).min().orElseThrow())), distance::clear);
    }
}
