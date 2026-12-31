package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Outlines the one of the two Siamese Lynxes that can be hit. The server shows angry villager particles above it and
 * moves them to the other cat after every hit. Particle, ranges and margin: SBO LynxHighlight.kt (Apache-2.0). Cats
 * are only read once such a particle came, so nothing is read while no lynx is about.
 */
final class LynxMark {
    static final String PARTICLE = "minecraft:angry_villager", CAT = "minecraft:cat";
    private static final int COLOUR = 0xFF9ECE6A;
    /** How long a cat counts after its last particle, and how long cats are still read after that. */
    private static final long EXPIRE = 1000, QUIET = 10_000;
    /** Room around the cat for its particles, which are wider than the outline. */
    private static final double PUFFS = 3;
    private static final double SIDEWAYS = 1.5, HEIGHT = 3, MARGIN = .2, TWIN = 8;

    private final Mobs mobs;
    private final Particles particles;
    private final Settings settings;
    private final InstantSource time;
    private final Setting<Boolean> setting, quiet;
    private final RenderLimits.Handle limits;
    private final WorldShapes.Handle shapes;
    private final Map<Integer, Long> hittable = new HashMap<>();
    private List<Shape> drawn = List.of();
    private Set<RenderLimits.Spot> hidden = Set.of();
    private Subscription sent, cats;
    private long last;

    LynxMark(FeatureContext context, Setting<Boolean> setting, Setting<Boolean> quiet) {
        this.setting = setting;
        this.quiet = quiet;
        limits = context.own(context.service(RenderLimits.class).apply(RenderLimits.Limits.NONE));
        mobs = context.service(Mobs.class);
        particles = context.service(Particles.class);
        settings = context.service(Settings.class);
        time = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own((Subscription) this::stop);
        context.on(ParticleSent.class, this::particle);
        context.on(MobsUpdated.class, ignored -> draw());
    }

    /** Only while the feature reads mobs. Cheap to repeat. */
    void start() {
        if (!settings.get(setting)) stop();
        else if (sent == null) sent = particles.watchSent(Set.of(PARTICLE));
    }

    void stop() {
        if (sent != null) sent.close();
        sent = null;
        forget();
    }

    private void forget() {
        if (cats != null) cats.close();
        cats = null;
        hittable.clear();
        show(List.of());
    }

    private void particle(ParticleSent packet) {
        if (sent == null || !PARTICLE.equals(packet.type())) return;
        last = packet.atMillis();
        if (cats == null) {
            cats = mobs.watchBodies(Set.of(CAT));
            return;
        }
        BodySeen cat = find(mobs.bodies(), packet.position());
        if (cat == null) return;
        for (BodySeen other : mobs.bodies())
            if (other.id() != cat.id() && other.position().distanceTo(cat.position()) <= TWIN) hittable.remove(other.id());
        hittable.put(cat.id(), last);
        draw();
    }

    /** The cat below a particle, or null when there is none or two stand too close to tell apart. */
    static BodySeen find(List<BodySeen> bodies, Vec3 at) {
        BodySeen nearest = null;
        double best = Double.MAX_VALUE, second = Double.MAX_VALUE;
        for (BodySeen body : bodies) {
            if (!CAT.equals(body.type()) || Math.abs(at.y() - body.position().y()) > HEIGHT) continue;
            double sideways = Math.hypot(at.x() - body.position().x(), at.z() - body.position().z());
            if (sideways > SIDEWAYS) continue;
            if (sideways < best) {
                second = best;
                best = sideways;
                nearest = body;
            } else second = Math.min(second, sideways);
        }
        return second - best < MARGIN ? null : nearest;
    }

    private void draw() {
        if (cats == null) return;
        long now = time.millis();
        if (now - last > QUIET) {
            forget();
            return;
        }
        hittable.values().removeIf(seen -> now - seen > EXPIRE);
        if (hittable.isEmpty()) {
            show(List.of());
            return;
        }
        var next = new ArrayList<Shape>();
        var spots = new HashSet<RenderLimits.Spot>();
        for (BodySeen body : mobs.bodies()) {
            if (!hittable.containsKey(body.id())) continue;
            next.add(new Shape.Outline(body.box().grow(.05), COLOUR, false, false));
            if (settings.get(quiet)) spots.add(new RenderLimits.Spot(body.position(), PUFFS, Set.of(PARTICLE)));
        }
        show(next);
        hide(spots);
    }

    /** The outline says what the particles say, without covering the cat. They are still heard of before they are hidden. */
    private void hide(Set<RenderLimits.Spot> spots) {
        if (hidden.equals(spots)) return;
        hidden = Set.copyOf(spots);
        limits.set(spots.isEmpty() ? RenderLimits.Limits.NONE
                : RenderLimits.Limits.of(RenderLimits.Local.particles(hidden)));
    }

    private void show(List<Shape> next) {
        if (next.isEmpty()) hide(Set.of());
        if (drawn.equals(next)) return;
        drawn = List.copyOf(next);
        shapes.set(drawn);
    }
}
