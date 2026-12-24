package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PathHit;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.ShownItem;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Where a held capsule would fly, land and what it would hit. */
@RegisterFeature(id = "foraging.capsule_aim", islands = {"safari"})
public final class CapsuleAimer implements Feature {
    private static final String PREFIX = "foraging.capsule_aim.";
    static final Set<String> CAPSULES = Set.of("CRITTER_CAPSULE", "MASTERFUL_CRITTER_CAPSULE");
    /** Shown with a critter ahead, always, or never. */
    public static final Setting<String> PATH = Setting.choice(PREFIX + "path", "critter", "critter", "always", "off");
    public static final Setting<Boolean> TARGET = Setting.toggle(PREFIX + "target", true);
    public static final Setting<Boolean> LANDING = Setting.toggle(PREFIX + "landing", true);

    public static final ValueKey<String> AIM = ValueKey.of("foraging.capsule_aim", String.class);
    public static final ValueKey<Double> DISTANCE = ValueKey.of("foraging.capsule_aim_distance", Double.class);

    private static final int LINE = 0xFF7AA2F7;
    /** About 25 degrees to either side. */
    private static final double AHEAD = .9;
    private static final long FLIGHT = 2500;

    private record View(Vec3 eye, Vec3 look) {}
    private record Aim(double reach, Optional<CapsuleSight.Critter> critter, Optional<Vec3> block) {}
    private record Shot(Vec3 eye, Vec3 look, long at, Set<Integer> before) {}

    private final CapsuleAim aim = new CapsuleAim();
    private Settings settings;
    private Values values;
    private Mobs mobs;
    private PlayerPosition player;
    private VisibleBlocks world;
    private InstantSource clock;
    private Tracker tracker;
    private WorldShapes.Handle shapes;
    private ValuePublisher<String> name;
    private ValuePublisher<Double> distance;
    private final List<Subscription> demand = new ArrayList<>();
    private CapsuleSight sight = new CapsuleSight();
    private List<Shape> drawn = List.of();
    private View view;
    private boolean fresh;
    private Shot shot;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        world = context.service(VisibleBlocks.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(Id.of("foraging_capsule"));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        name = context.own(values.publish(AIM));
        distance = context.own(values.publish(DISTANCE));
        context.own((Subscription) this::release);
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> held()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> held()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored ->
                aim.decode(tracker.label("aim").orElse(""))));
        for (Setting<?> setting : List.of(PATH, TARGET, LANDING)) {
            context.own(settings.onChange(setting, ignored -> fresh = true));
        }
        context.on(MobsUpdated.class, ignored -> read());
        context.on(ItemUsed.class, event -> {
            if (demand.isEmpty() || !CAPSULES.contains(event.item().id())) return;
            var before = new HashSet<Integer>();
            for (var item : mobs.shownItems()) if (CAPSULES.contains(item.item())) before.add(item.id());
            shot = new Shot(event.eye(), event.look(), event.atMillis(), before);
        });
        aim.decode(tracker.label("aim").orElse(""));
        context.scheduler().every(2, this::update);
        held();
    }

    private void held() {
        boolean ready = Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("safari")
                && values.get(SkyblockValues.HELD_ITEM).filter(item -> CAPSULES.contains(item.id())).isPresent();
        if (!ready) release();
        else if (demand.isEmpty()) {
            demand.add(mobs.need());
            demand.add(mobs.watchShown(CAPSULES));
        }
    }

    private void release() {
        demand.forEach(Subscription::close);
        demand.clear();
        sight = new CapsuleSight();
        shot = null;
        view = null;
        show(null);
    }

    private void read() {
        if (demand.isEmpty()) return;
        sight.see(mobs.nameTags(), mobs.nearby(), clock.millis());
        fresh = true;
        if (shot == null) return;
        long flown = clock.millis() - shot.at();
        if (flown > FLIGHT) {
            shot = null;
            return;
        }
        for (ShownItem item : mobs.shownItems()) {
            if (!CAPSULES.contains(item.item()) || shot.before().contains(item.id())) continue;
            var ratio = CapsuleAim.measure(shot.eye(), shot.look(), item.position());
            if (ratio.isEmpty()) continue;
            aim.learn(ratio.getAsDouble());
            tracker.setLabel("aim", aim.encode());
        }
    }

    private void update() {
        if (demand.isEmpty()) return;
        var feet = player.feet();
        var look = player.look();
        if (feet.isEmpty() || look.isEmpty()) {
            view = null;
            show(null);
            return;
        }
        var now = new View(feet.get().add(0, 1.62, 0), AxeFlight.direction(look.get()));
        if (!fresh && now.equals(view)) return;
        view = now;
        fresh = false;
        show(aimed(now));
    }

    private Aim aimed(View from) {
        // A tag is read every few ticks, so anything older than two reads has gone.
        var critters = sight.latest(clock.millis() - 600);
        if (!settings.get(PATH).equals("always") && critters.stream().noneMatch(c -> ahead(from, c.box().center()))) return null;
        var path = aim.path(from.eye(), from.look());
        Optional<PathHit> wall = world.pathHit(path);
        double reach = wall.map(hit -> Math.min(CapsuleAim.REACH,
                hit.segment() + path.get(hit.segment()).distanceTo(hit.point()))).orElse((double) CapsuleAim.REACH);
        var boxes = new ArrayList<Box>(critters.size());
        for (var c : critters) boxes.add(c.box().grow(.15));
        var hit = aim.first(from.eye(), from.look(), reach, boxes);
        return hit.isPresent() ? new Aim(hit.get().along(), Optional.of(critters.get(hit.get().index())), Optional.empty())
                : new Aim(reach, Optional.empty(), wall.map(PathHit::block));
    }

    private static boolean ahead(View from, Vec3 to) {
        double x = to.x() - from.eye().x(), y = to.y() - from.eye().y(), z = to.z() - from.eye().z();
        double length = Math.sqrt(x * x + y * y + z * z);
        return length <= CapsuleAim.REACH
                && x * from.look().x() + y * from.look().y() + z * from.look().z() >= AHEAD * length;
    }

    private void show(Aim now) {
        var next = new ArrayList<Shape>();
        var critter = now == null ? Optional.<CapsuleSight.Critter>empty() : now.critter();
        int color = critter.flatMap(c -> SafariCritter.color(c.name())).orElse(LINE);
        if (now != null) {
            if (!settings.get(PATH).equals("off")) next.add(new Shape.Arc(aim.drops(), now.reach(), color));
            if (settings.get(TARGET)) critter.ifPresent(c -> next.add(new Shape.Outline(c.box(), color, true, false)));
            if (settings.get(LANDING)) {
                now.block().ifPresent(b -> next.add(new Shape.Outline(
                        Box.block((int) b.x(), (int) b.y(), (int) b.z()), LINE, false, false)));
            }
        }
        if (!drawn.equals(next)) {
            drawn = List.copyOf(next);
            shapes.set(drawn);
        }
        if (critter.isEmpty()) {
            name.clear();
            distance.clear();
        } else {
            name.set(critter.get().name());
            distance.set(Math.round(now.reach() * 10) / 10.0);
        }
    }
}
