package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;

/**
 * Tells a flare that was launched here from one that was already burning. The client counts a stand's age
 * from when it first shows it, so a flare walked or warped up to also looks brand new.
 */
final class LaunchWatch {
    /** Stands come into view near the 48 blocks we read; one that appears this close was launched. */
    private static final double NEAR = 24;
    /** Farther than this between two reads is a teleport, after which old stands show up close by. */
    private static final double JUMP = 8;
    private static final Duration SETTLE = Duration.ofSeconds(3);
    /** From the click to the stand. */
    private static final Duration FLIGHT = Duration.ofSeconds(3);

    private final Map<DeployableKind, Instant> used = new EnumMap<>(DeployableKind.class);
    private Vec3 last;
    private Instant arrived = Instant.EPOCH;

    void player(Vec3 position, Instant now) {
        if (last == null || last.distanceTo(position) > JUMP) {
            arrived = now;
        }
        last = position;
    }

    void used(String item, Instant now) {
        for (var kind : HeadSkins.FLARES.values()) {
            if (kind.item.equals(item)) {
                used.put(kind, now);
            }
        }
    }

    /** Whether this new flare is the one the player just launched. One click claims one flare. */
    boolean claim(DeployableKind kind, double distance, Instant now) {
        Instant click = used.get(kind);
        if (click == null || distance > NEAR || now.isAfter(click.plus(FLIGHT))) {
            return false;
        }
        used.remove(kind);
        return true;
    }

    /** Whether a stand first seen at this distance also began to exist when it came into view. */
    boolean saw(Instant appeared, double distance) {
        return distance <= NEAR && !appeared.isBefore(arrived.plus(SETTLE));
    }

    void reset() {
        used.clear();
        last = null;
    }
}
