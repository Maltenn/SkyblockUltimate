package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Duration;
import java.time.Instant;

/** One name-tag id. A missing line never erases a previously observed owner or deadline. */
final class TotemClock {
    private TotemScan.Seen seen;
    private Instant end;
    private long last = -1;
    private long duration;
    private String owner = "";
    private boolean own;
    private final long referenceDuration;

    TotemClock() {
        this(0);
    }

    // Other placements inform the ownership guess only. Each meter learns independently.
    TotemClock(long referenceDuration) {
        this.referenceDuration = referenceDuration;
    }

    void observe(TotemScan.Seen next, Instant now, String self) {
        if (next.seconds().isPresent()) {
            long read = next.seconds().getAsLong();
            if (read != last) {
                end = now.plusSeconds(read);
                last = read;
                duration = Math.max(duration, read);
            }
        }
        if (!next.owner().isEmpty()) {
            owner = next.owner();
            own = owner.equalsIgnoreCase(self);
        } else if (seen == null) {
            own = next.distance() <= 4 && last > 0 && last >= referenceDuration - 2;
        }
        seen = next;
    }

    TotemScan.Seen seen() { return seen; }
    boolean own() { return own; }
    String owner() { return owner; }
    boolean timed() { return end != null; }

    long seconds(Instant now) {
        if (end == null || !now.isBefore(end)) return 0;
        Duration left = Duration.between(now, end);
        return left.getSeconds() + (left.getNano() == 0 ? 0 : 1);
    }

    float fraction(Instant now) {
        return duration == 0 ? -1 : Math.min(1f, (float) seconds(now) / duration);
    }

    boolean inRange(Vec3 player, int radius) {
        return seen.position().distanceTo(player) <= radius;
    }

    boolean expired(Instant now) {
        return timed() && !now.isBefore(end);
    }

    boolean forget(Instant now) {
        return timed() && !now.isBefore(end.plusSeconds(5));
    }
}
