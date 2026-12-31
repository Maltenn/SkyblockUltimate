package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.TrophySpotSignals.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "fishing.trophy_spots", islands = {"crimson_isle"})
public final class TrophySpots implements Feature {
    private static final String PREFIX = "fishing.trophy_spots.";
    public static final Setting<Boolean> SULPHUR = Setting.toggle(PREFIX + "sulphur", true);
    public static final Setting<Boolean> BOX = Setting.toggle(PREFIX + "sulphur_box", true).onlyIf(SULPHUR);
    public static final Setting<Boolean> GEYSER = Setting.toggle(PREFIX + "geyser", true);
    public static final Setting<String> MARK = MarkStyle.seen(PREFIX + "mark", MarkStyle.OUTLINE);

    public static final Setting<Boolean> HIDE_SMOKE = Setting.toggle(PREFIX + "hide_smoke", true);

    static final ValueKey<Boolean> IN_RANGE = ValueKey.of("fishing.sulphur_in_range", Boolean.class);
    static final ValueKey<Double> GAP = ValueKey.of("fishing.sulphur_distance", Double.class);
    static final ValueKey<Boolean> IN = ValueKey.of("fishing.geyser_in", Boolean.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of("fishing.geyser_distance", Long.class);
    static final Id SULPHUR_ENTERED = Id.of("fishing.sulphur_entered");
    static final Id GEYSER_ENTERED = Id.of("fishing.geyser_entered");

    private static final Set<String> ORES = Set.of(ORE);
    private static final String BOBBER = "minecraft:fishing_bobber";
    private static final int BLUE = 0xFF7AA2F7, GREEN = 0xFF7BE87B;

    private Settings settings;
    private Values values;
    private InstantSource clock;
    private Triggers triggers;
    private PlayerPosition player;
    private VisibleBlocks blocks;
    private BlockChanges changes;
    private Mobs mobs;
    private Particles particles;
    private WorldShapes.Handle shapes;
    private MarkParticles smoke;
    private List<Shape> drawn = List.of();
    private ValuePublisher<Boolean> inRange, in;
    private ValuePublisher<Double> gap;
    private ValuePublisher<Long> distance;

    private Subscription oreWatch, clouds, bodies, demand;
    private SulphurSpots ores;
    private GeyserSpots geysers;
    private Vec3 bobber;
    private VisibleBlocks.Survey sight;
    private List<SightedBlock> sighted;
    private long until;
    private int ticks;
    private boolean fishing, lava, volcano;
    private final Entry sulphurEntry = new Entry(SULPHUR_ENTERED);
    private final Entry geyserEntry = new Entry(GEYSER_ENTERED);

    @Override
    public void activate(FeatureContext ctx) {
        settings = ctx.service(Settings.class);
        values = ctx.service(Values.class);
        clock = ctx.service(InstantSource.class);
        triggers = ctx.service(Triggers.class);
        player = ctx.service(PlayerPosition.class);
        blocks = ctx.service(VisibleBlocks.class);
        changes = ctx.service(BlockChanges.class);
        try {
            mobs = ctx.service(Mobs.class);
            particles = ctx.service(Particles.class);
        } catch (IllegalStateException unavailable) {
            particles = null;
        }
        shapes = ctx.own(ctx.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        shapes.meaning(0x7BE87B, Tone.SUCCESS);
        shapes.meaning(0x7AA2F7, Tone.INFO);
        shapes.category(MarkerLook.HELPERS);
        smoke = new MarkParticles(ctx);
        inRange = ctx.own(values.publish(IN_RANGE));
        gap = ctx.own(values.publish(GAP));
        in = ctx.own(values.publish(IN));
        distance = ctx.own(values.publish(DISTANCE));
        ctx.own((Subscription) () -> {
            stopOre();
            stopClouds();
        });
        for (var setting : List.of(SULPHUR, BOX, GEYSER, HIDE_SMOKE))
            ctx.own(settings.onChange(setting, ignored -> configure()));
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.HELD_ITEM,
                SkyblockValues.BOBBER_LIQUID, SkyblockValues.AREA))
            ctx.own(values.observe(key, ignored -> configure()));
        ctx.on(BlockChanged.class, change -> {
            if (ores == null) return;
            if (ORE.equals(change.to())) ores.grown(change.position());
            else if (ORE.equals(change.from())) {
                ores.forget(change.position());
                update(false);
            }
        });
        ctx.on(ParticleSent.class, packet -> {
            if (geysers != null) geysers.accept(packet);
        });
        ctx.on(MobsUpdated.class, ignored -> {
            if (geysers == null) return;
            bobber = null;
            for (var body : mobs.bodies()) {
                if (BOBBER.equals(body.type()) && "own".equals(body.variant())) {
                    bobber = body.position();
                    break;
                }
            }
            update(false);
        });
        ctx.scheduler().every(1, this::tick);
        configure();
    }

    private void configure() {
        boolean crimson = "crimson_isle".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")));
        lava = "lava".equals(values.get(SkyblockValues.BOBBER_LIQUID).orElse(""));
        boolean active = crimson && (lava || RodKind.of(values.get(SkyblockValues.HELD_ITEM),
                p -> p.compiled()) == RodKind.Kind.LAVA_ROD);
        if (!crimson || active) until = 0;
        else if (fishing && until == 0) until = clock.millis() + 10_000;
        fishing = active || clock.millis() < until;
        volcano = crimson && VOLCANO.compiled().matcher(values.get(SkyblockValues.AREA).orElse("")).matches();
        if (fishing && settings.get(SULPHUR)) {
            if (ores == null) {
                ores = new SulphurSpots();
                sight = blocks.survey(ORES, SulphurSpots.RANGE);
                oreWatch = changes.watch(ORES);
                ticks = 0;
            }
        } else stopOre();
        watchClouds();
        update(false);
    }

    private void watchClouds() {
        if (fishing && volcano && settings.get(GEYSER) && particles != null
                && particles.sentAvailable() && mobs.bodiesAvailable()) {
            if (geysers == null) {
                geysers = new GeyserSpots();
                clouds = particles.watchSent(Set.of(CLOUD));
                demand = mobs.need();
                bodies = mobs.watchBodies(Set.of(BOBBER));
            }
        } else stopClouds();
    }

    private void stopOre() {
        if (oreWatch != null) oreWatch.close();
        oreWatch = null;
        if (sight != null) sight.close();
        sight = null;
        sighted = null;
        ores = null;
        sulphurEntry.previous = null;
    }

    private void stopClouds() {
        if (clouds != null) clouds.close();
        if (bodies != null) bodies.close();
        if (demand != null) demand.close();
        clouds = bodies = demand = null;
        geysers = null;
        bobber = null;
        geyserEntry.previous = null;
    }

    private void tick() {
        if (!fishing) return;
        if (until != 0 && clock.millis() >= until) {
            configure();
            return;
        }
        if (++ticks % 2 != 0) return;
        if (volcano) watchClouds();
        if (ores == null && geysers == null && drawn.isEmpty()) return;
        update(ticks % 10 == 0);
    }

    private void update(boolean scan) {
        Vec3 feet = fishing ? player.feet().orElse(null) : null;
        long now = clock.millis();
        var next = new ArrayList<Shape>();
        var choice = feet != null && ores != null ? sulphur(feet, scan) : null;
        if (choice == null) {
            inRange.clear();
            gap.clear();
            sulphurEntry.leave();
        } else {
            inRange.set(choice.inside());
            gap.set(Math.round(choice.gap() * 10) / 10.0);
            Vec3 p = choice.corner();
            Box block = new Box(p, p.add(1, 1, 1));
            int color = choice.inside() ? GREEN : BLUE;
            next.add(new Shape.Outline(block, color, false, false));
            if (!choice.inside() && settings.get(BOX))
                next.add(new Shape.Outline(block.grow(REACH), BLUE, false, false));
            label(next, block.center(), "Sulphur", "in range", choice.inside());
            sulphurEntry.read(choice.inside(), feet.distanceTo(block.center()), now);
        }
        double nearest = Double.POSITIVE_INFINITY, hit = Double.POSITIVE_INFINITY;
        boolean cast = feet != null && bobber != null && feet.distanceTo(bobber) <= 48;
        if (feet != null && geysers != null) {
            for (var center : geysers.visible(feet, now)) {
                // The ring says where it is. Its smoke would only hide the bobber.
                if (cast && settings.get(HIDE_SMOKE)) smoke.plume(center);
                double metres = feet.distanceTo(center);
                nearest = Math.min(nearest, metres);
                boolean inside = cast && GeyserSpots.inside(center, bobber, lava);
                if (inside) hit = Math.min(hit, metres);
                next.add(new Shape.Round(center, RADIUS, inside ? GREEN : BLUE, false));
                label(next, center, "Geyser", "bobber in", inside);
            }
        }
        if (Double.isFinite(nearest)) distance.set(Math.round(nearest));
        else distance.clear();
        if (Double.isFinite(nearest) && cast) {
            in.set(Double.isFinite(hit));
            geyserEntry.read(Double.isFinite(hit), hit, now);
        } else {
            in.clear();
            geyserEntry.leave();
        }
        smoke.publish();
        if (!drawn.equals(next)) {
            drawn = next;
            shapes.set(next);
        }
    }

    private SulphurSpots.Choice sulphur(Vec3 feet, boolean scan) {
        if (scan && sight.sighted() != sighted) {
            sighted = sight.sighted();
            ores.observe(sighted);
        }
        return ores.choose(feet);
    }

    private void label(List<Shape> next, Vec3 center, String name, String status, boolean inside) {
        next.add(new Shape.Label(center.add(0, 1.5, 0),
                inside ? name + " · " + status : name, inside ? GREEN : BLUE, false, !inside));
    }

    private final class Entry {
        private final Id id;
        private Boolean previous;
        private long ready;

        Entry(Id id) { this.id = id; }

        // Missing evidence before the first real reading must not arm an entry.
        void leave() {
            if (previous != null) previous = false;
        }

        void read(boolean inside, double metres, long now) {
            boolean entered = inside && Boolean.FALSE.equals(previous);
            previous = inside;
            if (entered && now >= ready) {
                ready = now + 10_000;
                triggers.fire(id, Map.of("distance", Math.round(metres)));
            }
        }
    }
}
