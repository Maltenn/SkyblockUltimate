package io.github.maltenn.skyblockultimate.domain.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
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
        nearby = List.copyOf(reader.read(seen));
        events.post(new MobsUpdated(nearby));
    }

    /** Leaving SkyBlock or the server forgets every mob. */
    public void clear() {
        if (!nearby.isEmpty()) {
            nearby = List.of();
            events.post(new MobsUpdated(nearby));
        }
    }
}
