package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

final class BugTrail {
    static final double JOIN_BLOCKS = 1.5;
    static final long CONFIRM_MS = 2_000;
    static final long EXPIRE_MS = 1_500;
    static final int MAX_TRAILS = 12;
    static final int MAX_PER_SECOND = 200;

    record Trail(Vec3 centre, long last) {}

    private static final class Track {
        final ArrayDeque<Long> times = new ArrayDeque<>();
        Trail tip;
        boolean confirmed;
    }

    private final List<Track> tracks = new ArrayList<>();
    private final int minParticles;
    private long second;
    private int offers;

    BugTrail(int minParticles) {
        this.minParticles = minParticles;
    }

    Optional<Trail> offer(Vec3 point, long now) {
        return offer(point, now, () -> false);
    }

    // Charge even rejected particles before doing any spatial checks.
    Optional<Trail> offer(Vec3 point, long now, BooleanSupplier blocked) {
        if (now / 1000 != second) {
            second = now / 1000;
            offers = 0;
        }
        if (++offers > MAX_PER_SECOND || blocked.getAsBoolean()) return Optional.empty();
        expire(now);
        Track track = tracks.stream().filter(t -> t.tip.centre.distanceTo(point) <= JOIN_BLOCKS)
                .min(Comparator.comparingDouble(t -> t.tip.centre.distanceTo(point))).orElse(null);
        if (track == null) {
            if (tracks.size() == MAX_TRAILS) tracks.removeFirst();
            track = new Track();
            tracks.add(track);
        }
        track.tip = new Trail(point, now);
        if (!track.confirmed) {
            while (!track.times.isEmpty() && now - track.times.getFirst() > CONFIRM_MS) track.times.removeFirst();
            track.times.addLast(now);
            if (track.times.size() >= minParticles) {
                track.confirmed = true;
                return Optional.of(track.tip);
            }
        }
        return Optional.empty();
    }

    List<Trail> confirmed(long now) {
        expire(now);
        return tracks.stream().filter(t -> t.confirmed).map(t -> t.tip).toList();
    }

    void expire(long now) {
        tracks.removeIf(t -> now - t.tip.last >= EXPIRE_MS);
    }

    boolean empty() { return tracks.isEmpty(); }

    void clear() {
        tracks.clear();
        offers = 0;
    }
}
