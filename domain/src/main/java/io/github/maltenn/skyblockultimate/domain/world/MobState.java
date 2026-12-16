package io.github.maltenn.skyblockultimate.domain.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * The {@link Mobs} service: counts the features that need mobs (so {@code platform} reads entities
 * only then) and keeps the latest read.
 */
public final class MobState implements Mobs {
    private final MobReader reader;
    private final SimpleEventBus events;
    private int needed;
    private List<Mob> nearby = List.of();

    public MobState(MobReader reader, SimpleEventBus events) {
        this.reader = Objects.requireNonNull(reader);
        this.events = Objects.requireNonNull(events);
    }

    @Override
    public Subscription need() {
        needed++;
        boolean[] closed = {false};
        return () -> {
            if (!closed[0]) {
                closed[0] = true;
                needed--;
                if (needed == 0) {
                    nearby = List.of();
                }
            }
        };
    }

    /** True while some feature needs mobs: {@code platform} reads entities only then. */
    public boolean wanted() {
        return needed > 0;
    }

    @Override
    public List<Mob> nearby() {
        return nearby;
    }

    public void accept(Facts.Entities seen) {
        if (!wanted()) {
            return;
        }
        List<Mob> previous = nearby;
        nearby = List.copyOf(reader.read(seen));
        if (!previous.isEmpty()) {
            deaths(previous, seen);
        }
        events.post(new MobsUpdated(nearby));
    }

    private void deaths(List<Mob> previous, Facts.Entities seen) {
        var dead = new HashSet<Integer>();
        var present = new HashSet<Integer>();
        for (var entity : seen.entities()) {
            (Facts.SeenEntity.DEAD.equals(entity.kind()) ? dead : present).add(entity.id());
        }
        var player = new Vec3(seen.x(), seen.y(), seen.z());
        for (Mob mob : previous) {
            // Only bodies. A tag can linger after death or change id when it attaches to a body.
            if (mob.box().isEmpty() || present.contains(mob.id())) {
                continue;
            }
            long hp = mob.health().orElse(-1);
            long max = mob.maxHealth().orElse(0);
            boolean vanishedLow = hp >= 0 && hp <= max / 20 && mob.position().distanceTo(player) <= 16;
            if (dead.contains(mob.id()) || vanishedLow) {
                events.post(new MobDied(mob.id(), mob.name(), mob.maxHealth(), mob.lines(), false));
            }
        }
    }

    /** Leaving SkyBlock or the server forgets every mob. */
    public void clear() {
        if (!nearby.isEmpty()) {
            nearby = List.of();
            events.post(new MobsUpdated(nearby));
        }
    }
}
