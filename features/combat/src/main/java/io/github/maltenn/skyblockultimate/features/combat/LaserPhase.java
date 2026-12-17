package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Ride;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;

/** One fight. Only actual mob reads advance the missing-seat and pinned-health checks. */
final class LaserPhase {
    enum Stage { NONE, SHIELD, DAMAGE, LASER }
    enum Source { RIDE, HEALTH }
    sealed interface Event permits Started, Ended, Soon {}
    record Started(int index, int total, double secondsLeft, Source source) implements Event {}
    record Ended(int index, double lastedSeconds, boolean measured) implements Event {}
    record Soon(int index, long healthLeft) implements Event {}
    record Sample(long now, int bossId, Optional<Ride> ride, boolean rideReadable,
                  OptionalLong health, OptionalLong maxHealth, boolean shieldUp, int tier) {}
    record Snapshot(Stage stage, double secondsLeft, double length, int index, int total,
                    OptionalLong healthToNext, Source source, List<Event> events) {}
    record Options(List<Double> thresholds, long soonPercent, boolean estimate, double length) {
        long margin(long maxHealth) {
            return Math.round(maxHealth * soonPercent / 100.0);
        }
    }

    private final Set<Double> warned = new HashSet<>();
    private Integer boss;
    private int count;
    private int index;
    private int total;
    private Source source;
    private int vehicle;
    private long start;
    private boolean fresh;
    private long firstMiss = -1;
    private long pinned = -1;
    private long pinnedSince;
    private long target;
    private boolean consumed;

    Snapshot gone(long now) {
        var events = new ArrayList<Event>();
        if (source != null) end(now, false, events);
        boss = null;
        count = index = total = 0;
        warned.clear();
        pinned = -1;
        return new Snapshot(Stage.NONE, 0, 0, 0, 0, OptionalLong.empty(), null, List.copyOf(events));
    }

    Snapshot update(Sample sample, Options options) {
        return update(sample, options, true);
    }

    // Re-evaluate settings without treating the last sample as another seat or health observation.
    Snapshot update(Sample sample, Options options, boolean newRead) {
        long now = sample.now();
        var events = new ArrayList<Event>();
        if (boss != null && boss != sample.bossId()) events.addAll(gone(now).events());
        boss = sample.bossId();
        long max = sample.tier() == 4 ? sample.maxHealth().orElse(0) : 0;
        long health = sample.health().orElse(-1);
        var points = options.thresholds();
        int passed = 0;
        long nearest = -1;
        long margin = options.margin(max);
        OptionalLong next = OptionalLong.empty();
        if (max > 0 && health >= 0) {
            for (double fraction : points) {
                long threshold = Math.round(max * fraction);
                long gap = health - threshold;
                if (gap > 2 * margin) warned.remove(fraction);
                if (gap <= 0) passed++;
                else if (next.isEmpty()) next = OptionalLong.of(gap);
                if (Math.abs(gap) <= max * .003) nearest = threshold;
            }
        }

        if (sample.rideReadable() && newRead) {
            pinned = -1;
            Ride seat = sample.ride().orElse(null);
            if (source == Source.HEALTH) end(now, false, events);
            if (seat != null) {
                if (source == Source.RIDE && seat.vehicleId() != vehicle) end(now, false, events);
                firstMiss = -1;
                if (source == null) {
                    vehicle = seat.vehicleId();
                    fresh = seat.ageTicks() <= 10;
                    start = now - seat.ageTicks() * 50;
                    source = Source.RIDE;
                }
            } else if (source == Source.RIDE) {
                // Confirm on the second absence, but don't add the confirmation delay to training.
                if (firstMiss < 0) firstMiss = now;
                else end(firstMiss, fresh, events);
            }
        } else if (!sample.rideReadable() && (newRead || !options.estimate())) {
            if (source == Source.RIDE) end(now, false, events);
            estimate(sample, options, max, health, nearest, events);
        }

        if (source != null && index == 0) {
            count++;
            total = max > 0 ? points.size() : 0;
            index = total > 0 && health >= 0 ? Math.max(1, passed) : count;
            events.add(new Started(index, total, left(now, options.length()), source));
        }
        if (source == null && next.isPresent() && next.getAsLong() <= margin && warned.add(points.get(passed))) {
            events.add(new Soon(passed + 1, next.getAsLong()));
        }
        Stage stage = source != null ? Stage.LASER : sample.shieldUp() ? Stage.SHIELD : Stage.DAMAGE;
        return new Snapshot(stage, left(now, options.length()), options.length(), index, total,
                next, source, List.copyOf(events));
    }

    private void estimate(Sample sample, Options options, long max, long health, long nearest, List<Event> events) {
        long now = sample.now();
        boolean allowed = options.estimate() && max > 0;
        if (source == Source.HEALTH) {
            if (!allowed || (health >= 0 && health < target - max * .005)
                    || now - start >= (options.length() + 3) * 1000) {
                end(now, false, events);
            }
            return;
        }
        if (!allowed || sample.shieldUp() || nearest < 0) {
            pinned = -1;
        } else if (health != pinned || target != nearest) {
            pinned = health;
            pinnedSince = now;
            target = nearest;
            consumed = false;
        } else if (!consumed && now - pinnedSince >= 1000) {
            start = pinnedSince;
            source = Source.HEALTH;
            consumed = true;
        }
    }

    double left(long now, double length) {
        return source == null ? 0 : Math.max(0, length - (now - start) / 1000.0);
    }

    private void end(long now, boolean measured, List<Event> events) {
        events.add(new Ended(index, (now - start) / 1000.0, measured));
        source = null;
        index = total = 0;
        firstMiss = -1;
    }
}
