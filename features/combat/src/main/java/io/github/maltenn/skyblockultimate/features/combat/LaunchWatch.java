package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Tells a deployable that was placed here from one that was already there. The client counts a stand's age
 * from when it first shows it, so one walked or warped up to also looks brand new.
 */
final class LaunchWatch {
    /** Stands come into view near the 48 blocks we read; one that appears this close was launched. */
    private static final double NEAR = 24;
    /** Farther than this between two reads is a teleport, after which old stands show up close by. */
    private static final double JUMP = 8;
    private static final Duration SETTLE = Duration.ofSeconds(3);
    /** From the click to the stand. */
    private static final Duration FLIGHT = Duration.ofSeconds(3);
    /** A stand can take a moment to show its time, and only then is it claimed. */
    private static final Duration KEPT = Duration.ofSeconds(10);
    /** From your eyes to what you set down. Feesh looks within 5 blocks of your feet; flares fly further. */
    private static final double REACH = 8;

    private record Click(Vec3 eye, Instant time) {}

    private final Map<DeployableKind, List<Click>> clicks = new EnumMap<>(DeployableKind.class);
    /** What the latest click was with; null for anything else than a deployable. */
    private DeployableKind latest;
    private Vec3 last;
    private Instant arrived = Instant.EPOCH;

    void player(Vec3 position, Instant now) {
        if (last == null || last.distanceTo(position) > JUMP) {
            arrived = now;
        }
        last = position;
    }

    void used(String item, Vec3 eye, Instant now) {
        latest = DeployableKind.of(item);
        if (latest != null) {
            var list = clicks.computeIfAbsent(latest, kind -> new ArrayList<>());
            list.removeIf(click -> now.isAfter(click.time().plus(KEPT)));
            list.add(new Click(eye, now));
        }
    }

    /** The server refused the latest click. Earlier ones stay: a double click places one and is refused one. */
    void refused() {
        var list = latest == null ? null : clicks.get(latest);
        if (list != null && !list.isEmpty()) {
            list.removeLast();
        }
        latest = null;
    }

    /** Blocks from the nearest click with this kind. */
    double distance(DeployableKind kind, Vec3 position) {
        return clicks.getOrDefault(kind, List.of()).stream()
                .mapToDouble(click -> click.eye().distanceTo(position)).min().orElse(Double.MAX_VALUE);
    }

    /** Whether one that appeared then and there is what the player just placed. Clicks so far claim only one. */
    boolean claim(DeployableKind kind, Vec3 position, Instant appeared) {
        var list = clicks.get(kind);
        if (list == null) {
            return false;
        }
        double reach = kind.flare() ? NEAR : REACH;
        boolean mine = list.stream().anyMatch(click -> !click.time().isAfter(appeared)
                && !appeared.isAfter(click.time().plus(FLIGHT)) && click.eye().distanceTo(position) <= reach);
        if (mine) {
            list.clear();
        }
        return mine;
    }

    /** Whether a stand first seen at this distance also began to exist when it came into view. */
    boolean saw(Instant appeared, double distance) {
        return distance <= NEAR && !appeared.isBefore(arrived.plus(SETTLE));
    }

    void reset() {
        clicks.clear();
        latest = null;
        last = null;
    }
}
