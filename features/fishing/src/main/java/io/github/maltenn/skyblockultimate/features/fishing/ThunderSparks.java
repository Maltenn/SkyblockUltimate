package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Highlights Thunder Sparks the client shows and counts the ones you collect. */
@RegisterFeature(id = "fishing.thunder_sparks", islands = {"crimson_isle", "private_island", "dynamic"})
public final class ThunderSparks implements Feature {
    private static final double BOX_LIFT = 0.0; // unverified: held skull height
    private static final String THUNDER = SeaCreatureCatalog.byKey("thunder").orElseThrow().name();
    private static final String PREFIX = "fishing.thunder_sparks.";
    public static final Setting<String> COLOR = Setting.text(PREFIX + "color", "FFFFE36E");
    public static final Setting<Boolean> LABELS = Setting.toggle(PREFIX + "labels", true);
    public static final Setting<Long> LABEL_RANGE = Setting.wholeNumber(PREFIX + "label_range", 16, 4, 48);
    public static final Setting<Long> PICKUP_RANGE = Setting.wholeNumber(PREFIX + "pickup_range", 3, 1, 6);
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<String> TEXTURES = Setting.text(PREFIX + "textures", "");

    static final ValueKey<Long> NEARBY = ValueKey.of("fishing.thunder_sparks_nearby", Long.class);
    static final ValueKey<Double> NEAREST = ValueKey.of("fishing.thunder_spark_nearest", Double.class);
    static final ValueKey<Long> OLDEST = ValueKey.of("fishing.thunder_spark_oldest", Long.class);
    static final ValueKey<Long> COLLECTED = ValueKey.of("fishing.thunder_sparks_collected", Long.class);
    static final ValueKey<Long> MISSED = ValueKey.of("fishing.thunder_sparks_missed", Long.class);
    static final ValueKey<String> CANDIDATE = ValueKey.of("fishing.thunder_spark_candidate", String.class);
    static final Id APPEARED = Id.of("fishing.thunder_sparks_appeared");
    static final Id PICKED_UP = Id.of("fishing.thunder_spark_collected");

    private final SparkWatch watch = new SparkWatch();
    // MobDied carries the body id but no position. Deaths precede the next MobsUpdated.
    private final Map<Integer, Vec3> thunders = new HashMap<>();
    private Vec3 death;
    private long deadline;
    private Set<String> textures;
    private Settings settings;
    private Mobs mobs;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> nearby;
    private ValuePublisher<Double> nearest;
    private ValuePublisher<Long> oldest;
    private ValuePublisher<Long> collected;
    private ValuePublisher<Long> missed;
    private ValuePublisher<String> candidate;
    private static final Setting<Boolean> ENABLED = Setting.toggle("fishing.thunder_sparks.enabled", true);

    /** This session's totals. Every island change restarts the feature, so they live outside. */
    private static final class Session {
        private long pickups, losses;
        private Subscription leaving;
        private String home;

        /** Another island begins a new session. The same one on another server does not. */
        void arrive(Optional<String> island) {
            island.map(Islands::id).filter(id -> !id.isEmpty()).ifPresent(id -> {
                if (home != null && !home.equals(id)) pickups = losses = 0;
                home = id;
            });
        }

        /** The totals end when the player arrives on another island, which happens while the feature is off. */
        void awaitLeaving(Values values) {
            stay();
            arrive(values.get(SkyblockValues.ISLAND));
            leaving = values.observe(SkyblockValues.ISLAND, this::arrive);
        }

        void stay() {
            if (leaving != null) leaving.close();
            leaving = null;
        }
    }
    private static final AcrossWarps<Session> SESSION = new AcrossWarps<>(Session::new);
    private Session session;
    private Subscription need;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        for (var setting : List.of(COLOR, LABELS, LABEL_RANGE, PICKUP_RANGE, ALERT, SOUND)) settings.get(setting);
        textures = SparkTextures.of(settings.get(TEXTURES));
        context.own(settings.onChange(TEXTURES, extra -> {
            textures = SparkTextures.of(extra);
            clearLive();
        }));
        mobs = context.service(Mobs.class);
        context.own((Subscription) this::release);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        var values = context.service(Values.class);
        nearby = context.own(values.publish(NEARBY));
        nearest = context.own(values.publish(NEAREST));
        oldest = context.own(values.publish(OLDEST));
        collected = context.own(values.publish(COLLECTED));
        missed = context.own(values.publish(MISSED));
        candidate = context.own(values.publish(CANDIDATE));
        context.own(() -> {
            if (!settings.get(ENABLED)) SESSION.forget(values);
            else session.awaitLeaving(values);
        });
        SESSION.of(values).stay();
        session(SESSION.of(values));
        context.own(values.observe(SkyblockValues.PROFILE_ID,
                id -> id.ifPresent(profile -> session(SESSION.of(values, profile)))));
        session.arrive(values.get(SkyblockValues.ISLAND));
        session(session);
        context.own(values.observe(SkyblockValues.ISLAND, island -> {
            reset();
            session.arrive(island);
            session(session);
            demand(values);
        }));
        context.own(values.observe(SkyblockValues.PROFILE_MODE, ignored -> demand(values)));
        demand(values);
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.on(MobDied.class, event -> {
            if (!THUNDER.equals(event.name())) return;
            death = thunders.get(event.id());
            deadline = clock.millis() + 5000;
            candidate.clear();
        });
        context.on(MobsUpdated.class, this::update);
    }

    /** Thunder comes to a private island only on a Stranded profile. */
    private void demand(Values values) {
        boolean wanted = "crimson_isle".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))
                || values.get(SkyblockValues.PROFILE_MODE).orElse("").equals("Stranded");
        if (!wanted) release();
        else if (need == null) need = mobs.need();
    }

    private void release() {
        if (need != null) need.close();
        need = null;
    }

    private void session(Session next) {
        session = next;
        collected.set(next.pickups);
        missed.set(next.losses);
    }

    private void reset() {
        thunders.clear();
        death = null;
        candidate.clear();
        clearLive();
    }

    private void clearLive() {
        watch.clear();
        shapes.set(List.of());
        nearby.clear();
        nearest.clear();
        oldest.clear();
    }

    private void update(MobsUpdated event) {
        if (mobs.player().isEmpty()) {
            reset();
            return;
        }
        thunders.clear();
        for (var mob : event.mobs()) {
            if (THUNDER.equals(mob.name())) thunders.put(mob.id(), mob.position());
        }
        long now = clock.millis();
        if (now >= deadline) death = null;
        if (death != null) {
            inspect(mobs.heldHeads());
            inspect(mobs.heads());
        }
        var snapshot = watch.update(mobs.heldHeads(), mobs.heads(), mobs.player(), textures, now,
                settings.get(PICKUP_RANGE));
        var live = snapshot.live();
        if (live.isEmpty() && snapshot.collected() == 0 && snapshot.missed() == 0) return;
        if (live.isEmpty()) {
            clearLive();
        } else {
            draw(live);
            nearby.set((long) live.size());
            nearest.set(Math.round(live.getFirst().distance() * 10) / 10.0);
            oldest.set(live.stream().mapToLong(SparkWatch.Spark::ageSeconds).max().orElseThrow());
            if (snapshot.appeared() > 0) announce(snapshot.appeared(), live.getFirst().position());
        }
        if (snapshot.missed() > 0) {
            session.losses += snapshot.missed();
            missed.set(session.losses);
        }
        for (int i = 0; i < snapshot.collected(); i++) {
            collected.set(++session.pickups);
            triggers.fire(PICKED_UP, Map.of("total", session.pickups));
        }
    }

    private void inspect(List<HeadStand> heads) {
        for (var head : heads) {
            String hash = head.texture();
            if (!hash.isBlank() && !textures.contains(hash) && head.position().distanceTo(death) <= 6) {
                candidate.set(hash);
            }
        }
    }

    private void announce(int count, Vec3 at) {
        if (settings.get(ALERT)) alerts.line("Thunder Sparks · " + count, 2);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        triggers.fire(APPEARED, Map.of("count", count, "x", (int) Math.floor(at.x()),
                "y", (int) Math.floor(at.y()), "z", (int) Math.floor(at.z())));
    }

    private void draw(List<SparkWatch.Spark> live) {
        int color = parseColor(settings.get(COLOR));
        long range = settings.get(LABELS) ? settings.get(LABEL_RANGE) : -1;
        List<Shape> result = new ArrayList<>();
        for (var spark : live) {
            var box = Box.around(spark.position().add(0, BOX_LIFT, 0), .5, .5);
            result.add(new Shape.Outline(box, 0x55000000 | color, true, false));
            if (spark.distance() <= range) {
                result.add(new Shape.Label(spark.position().add(0, 1.5, 0),
                        "Thunder Spark · " + spark.ageSeconds() + "s", 0xff000000 | color, false, true));
            }
        }
        shapes.set(result);
    }

    private static int parseColor(String text) {
        String hex = text.strip();
        if (hex.startsWith("#")) hex = hex.substring(1);
        try {
            if (hex.length() == 8 || hex.length() == 6) return Integer.parseUnsignedInt(hex, 16) & 0xffffff;
        } catch (NumberFormatException ignored) {
            // Keep the default while the user edits the setting.
        }
        return Integer.parseUnsignedInt(COLOR.defaultValue(), 16) & 0xffffff;
    }
}
