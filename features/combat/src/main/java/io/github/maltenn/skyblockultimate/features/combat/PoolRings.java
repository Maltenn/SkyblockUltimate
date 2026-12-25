package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.AbilityAreas.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.PetHistory;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

final class PoolRings {
    static final ValueKey<Long> POOLS = ValueKey.of("combat.healing_pools", Long.class);
    static final ValueKey<Double> DISTANCE = ValueKey.of("combat.healing_pool_distance", Double.class);
    static final ValueKey<Boolean> INSIDE = ValueKey.of("combat.healing_pool_inside", Boolean.class);
    private final Values values;
    private final Settings settings;
    private final PetHistory history;
    private final Particles particles;
    private final PlayerPosition player;
    private final Triggers triggers;
    private final ValuePublisher<Long> count;
    private final ValuePublisher<Double> distance;
    private final ValuePublisher<Boolean> inside;
    private final WorldShapes.Handle shapes;
    private final HealingPools pools = new HealingPools();
    private final AbilityAreaRing ring = new AbilityAreaRing(1.5);
    private final List<HealingPools.Pool> nearby = new ArrayList<>(HealingPools.LIMIT);
    private final Vec3[] drawn = new Vec3[3];
    private final int[] colors = new int[3];
    private Subscription watch;
    private String pet;
    private int normal, low;
    private boolean labelled, line;
    private long previousCount;
    private double previousDistance;
    private boolean previousInside;

    PoolRings(FeatureContext context, Runnable update) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        history = context.service(PetHistory.class);
        particles = context.service(Particles.class);
        player = context.service(PlayerPosition.class);
        triggers = context.service(Triggers.class);
        count = context.own(values.publish(POOLS));
        distance = context.own(values.publish(DISTANCE));
        inside = context.own(values.publish(INSIDE));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own((Subscription) this::stop);
        context.on(PetReading.class, reading -> {
            String next = name(reading);
            if (Objects.equals(pet, next)) return;
            pet = next;
            pools.clear();
            checkWatch();
            update.run();
        });
        context.on(ParticleSent.class, packet -> {
            if (watch == null) return;
            if (!particles.sentAvailable()) {
                stop();
                update.run();
                return;
            }
            var pool = pools.accept(packet);
            if (pool == null) return;
            player.feet().ifPresent(feet -> triggers.fire(Id.of("combat.healing_pool"),
                    Map.of("distance", rounded(feet.distanceTo(pool.centre)))));
            update.run();
        });
        reset();
    }

    private static String name(PetReading reading) {
        return reading.dismissed() ? "" : reading.name().isBlank() ? null : reading.name();
    }

    void reset() {
        pools.clear();
        pet = Profiles.key(values).flatMap(history::last).map(PoolRings::name).orElse(null);
        checkWatch();
    }

    void configure(int normal, int low) {
        this.normal = normal;
        this.low = low;
        checkWatch();
    }

    private void checkWatch() {
        if (settings.get(POOL) && "crimson_isle".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))
                && particles.sentAvailable() && (pet == null || settings.get(POOL_ANY_PET)
                || HealingPoolPatterns.WISP.compiled().matcher(pet).matches())) {
            if (watch == null) watch = particles.watchSent(Set.of(HealingPools.CLOUD));
        } else stop();
    }

    private void stop() {
        if (watch != null) watch.close();
        watch = null;
        pools.clear();
    }

    boolean update(long now) {
        if (watch != null && !particles.sentAvailable()) stop();
        var live = pools.live(now);
        if (live.isEmpty() && previousCount == 0) return false;
        Vec3 feet = live.isEmpty() ? null : player.feet().orElse(null);
        nearby.clear();
        boolean within = false;
        if (feet != null) {
            long range = settings.get(POOL_RANGE);
            for (var pool : live) {
                double d = feet.distanceTo(pool.centre);
                if (d > range) continue;
                int index = nearby.size();
                while (index > 0 && d < feet.distanceTo(nearby.get(index - 1).centre)) index--;
                nearby.add(index, pool);
                if (pool.inside(feet)) {
                    within = true;
                    if (!pool.entered) {
                        pool.entered = true;
                        triggers.fire(Id.of("combat.healing_pool_entered"), Map.of());
                    }
                }
            }
        }
        publish(nearby.isEmpty() ? 0 : rounded(feet.distanceTo(nearby.getFirst().centre)), within);
        draw(feet, !nearby.isEmpty() && !within && hurt());
        return !live.isEmpty();
    }

    private boolean hurt() {
        long threshold = settings.get(POOL_LOW);
        long health = values.get(SkyblockValues.HEALTH).orElse(-1L);
        long max = values.get(SkyblockValues.MAX_HEALTH).orElse(-1L);
        return threshold > 0 && health >= 0 && max > 0 && health * 100.0 <= threshold * (double) max;
    }

    private static double rounded(double d) { return Math.round(d * 10) / 10.0; }

    private void publish(double d, boolean within) {
        if (nearby.isEmpty()) {
            if (previousCount == 0) return;
            count.clear();
            distance.clear();
            inside.clear();
        } else {
            if (previousCount != nearby.size()) count.set((long) nearby.size());
            if (previousCount == 0 || previousDistance != d) distance.set(d);
            if (previousCount == 0 || previousInside != within) inside.set(within);
        }
        previousCount = nearby.size();
        previousDistance = d;
        previousInside = within;
    }

    private void draw(Vec3 feet, boolean label) {
        boolean lead = label && settings.get(POOL_LINE);
        boolean changed = labelled != label || line != lead;
        labelled = label;
        line = lead;
        for (int i = 0; i < drawn.length; i++) {
            var pool = i < nearby.size() ? nearby.get(i) : null;
            Vec3 centre = pool == null ? null : pool.centre;
            int color = i == 0 && label ? low : normal;
            if (pool != null && pool.inside(feet)) color = (color >>> 25 << 24) | (color & 0xFFFFFF);
            changed |= !Objects.equals(drawn[i], centre) || centre != null && colors[i] != color;
            drawn[i] = centre;
            colors[i] = color;
        }
        if (!changed) return;
        var picture = new ArrayList<Shape>(145);
        for (int i = 0; i < drawn.length && drawn[i] != null; i++) {
            picture.addAll(ring.lines(drawn[i], colors[i]));
        }
        if (label) picture.add(new Shape.Label(drawn[0].add(0, 1.5, 0), "Heal", low, false, false));
        if (lead) picture.add(new Shape.Lead(drawn[0].add(0, .1, 0), low));
        shapes.set(picture);
    }
}
