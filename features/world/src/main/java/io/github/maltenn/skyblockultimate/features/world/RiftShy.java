package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Local warnings and estimated time lost to visible Shy cues. */
@RegisterFeature(id = "world.rift_shy", islands = {RiftTime.ISLAND, "the_rift"})
public final class RiftShy implements Feature {
    private static final int RED = 0x80F25155, AMBER = 0x70FFC65A;
    private static final String PREFIX = "world.rift_shy.";
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 8, 3, 16);
    public static final Setting<Boolean> FACING_ONLY = Setting.toggle(PREFIX + "facing_only", true);
    public static final Setting<Long> FACING_DEGREES = Setting.wholeNumber(PREFIX + "facing_degrees", 40, 10, 90).onlyIf(FACING_ONLY);
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<Boolean> OUTLINE = Setting.toggle(PREFIX + "outline", true);
    public static final Setting<Boolean> TRACK_LOSS = Setting.toggle(PREFIX + "track_loss", true);

    static final ValueKey<Long> CUES = ValueKey.of("world.shy_cues", Long.class);
    static final ValueKey<Double> DISTANCE = ValueKey.of("world.shy_distance", Double.class);
    static final ValueKey<Boolean> FACING = ValueKey.of("world.shy_facing", Boolean.class);
    static final ValueKey<Long> STOLEN = ValueKey.of("world.shy_stolen_session", Long.class);
    static final ValueKey<Long> LOST = ValueKey.of("world.shy_lost_session", Long.class);
    static final ValueKey<Long> DODGED = ValueKey.of("world.shy_dodged_session", Long.class);
    static final Id WARNING = Id.of("world.shy_warning");
    static final Id STOLE = Id.of("world.shy_stole");
    static final Id DODGE = Id.of("world.shy_dodged");

    private Settings settings;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> count, stolen, lost, dodged;
    private ValuePublisher<Double> distance;
    private ValuePublisher<Boolean> facing;
    private ShyWatch watch;
    private record Snapshot(List<NameTag> tags, List<Mob> mobs, Vec3 feet, Optional<Look> look) {}
    private Snapshot snapshot;
    private record Mark(int id, Box box, boolean facing) {}
    private List<Mark> marked = List.of();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_rift_shy"));
        context.own(tracker.onReset(this::totals));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        Values values = context.service(Values.class);
        count = context.own(values.publish(CUES));
        distance = context.own(values.publish(DISTANCE));
        facing = context.own(values.publish(FACING));
        stolen = context.own(values.publish(STOLEN));
        lost = context.own(values.publish(LOST));
        dodged = context.own(values.publish(DODGED));
        reset();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(triggers.listen(Id.of("world.rift_change"), this::change));
        Mobs mobs = context.service(Mobs.class);
        PlayerPosition player = context.service(PlayerPosition.class);
        context.own(mobs.need());
        context.on(MobsUpdated.class, event -> {
            if (mobs.player().isEmpty()) {
                reset();
                return;
            }
            snapshot = new Snapshot(mobs.nameTags(), event.mobs(), mobs.player().orElseThrow(), player.look());
            refresh();
        });
        for (var setting : List.of(RANGE, FACING_ONLY, FACING_DEGREES, OUTLINE, TRACK_LOSS))
            context.own(settings.onChange(setting, ignored -> refresh()));
    }

    private void reset() {
        snapshot = null;
        watch = new ShyWatch();
        draw(List.of());
        count.clear();
        facing.clear();
        distance.clear();
        totals();
    }

    private void refresh() {
        if (snapshot == null) return;
        var cues = watch.find(snapshot.tags(), snapshot.mobs(), snapshot.feet(),
                settings.get(FACING_ONLY) ? snapshot.look() : Optional.empty(),
                settings.get(RANGE), settings.get(FACING_DEGREES));
        var reading = watch.read(cues, clock.millis(), settings.get(TRACK_LOSS));
        count.set((long) cues.size());
        boolean looking = false;
        for (var cue : cues) {
            if (cue.facing()) {
                looking = true;
                break;
            }
        }
        facing.set(looking);
        if (cues.isEmpty()) distance.clear();
        else distance.set(tenth(cues.getFirst().distance()));
        draw(!cues.isEmpty() && settings.get(OUTLINE) ? cues.subList(0, Math.min(4, cues.size())) : List.of());
        reading.warning().ifPresent(cue -> {
            if (settings.get(TITLE)) {
                alerts.title("Look away", 2);
                triggers.fire(WARNING, Map.of("distance", tenth(cue.distance()), "cues", (long) cues.size()));
            }
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
        });
        for (int i = 0; i < reading.dodges(); i++) {
            tracker.add("dodged", 1);
            totals();
            triggers.fire(DODGE, Map.of());
        }
    }

    private static double tenth(double n) { return Math.round(n * 10) / 10.0; }

    private void draw(List<ShyWatch.Cue> cues) {
        if (cues.isEmpty() && marked.isEmpty()) return;
        var next = cues.stream().map(c -> new Mark(c.id(), c.box(), c.facing())).toList();
        if (next.equals(marked)) return;
        marked = next;
        shapes.set(marked.stream().map(m -> new Shape.Outline(m.box(), m.facing() ? RED : AMBER, false, false)).toList(),
                marked.stream().filter(Mark::facing).map(m -> Shape.Label.over(m.box(), "Sees you", RED | 0xFF000000)).toList());
    }

    private void change(Map<String, Object> fields) {
        if (settings.get(TRACK_LOSS) && fields.get("seconds") instanceof Long seconds && seconds < 0
                && watch.loss(clock.millis())) {
            tracker.add("stolen", 1);
            tracker.add("lost", -seconds);
            totals();
            triggers.fire(STOLE, Map.of("seconds", -seconds));
        }
    }

    private void totals() {
        stolen.set((long) tracker.session("stolen"));
        lost.set((long) tracker.session("lost"));
        dodged.set((long) tracker.session("dodged"));
    }
}
