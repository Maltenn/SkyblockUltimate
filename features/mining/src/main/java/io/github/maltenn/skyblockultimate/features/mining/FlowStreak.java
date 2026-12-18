package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.LinkedHashMap;
import java.util.Optional;

/** Only direct breaks and ability results advance the deadline. */
final class FlowStreak {
    record Ended(long blocks, long seconds, boolean maxed) {}
    private record Hit(long at, String material, boolean direct) {}

    private final LinkedHashMap<Vec3, Hit> recent = new LinkedHashMap<>();
    private long count, start, deadline;
    private long cappedAt = -1;

    boolean own(Vec3 position, String material, long now) {
        expire(now);
        Hit prior = recent.get(position);
        if (prior != null && now - prior.at < (prior.direct ? 1000 : 2000)) return false;
        remember(position, new Hit(now, material, true));
        return bulk(1, now);
    }

    boolean spread(Vec3 position, String material, long now) {
        expire(now);
        if (count == 0) return false;
        Hit prior = recent.get(position);
        if (prior != null && now - prior.at < 2000) return false;
        for (var entry : recent.reversed().entrySet()) {
            Hit hit = entry.getValue();
            if (now - hit.at > 500) break;
            Vec3 p = entry.getKey();
            if (hit.direct && hit.material.equals(material)
                    && Math.abs(p.x() - position.x()) <= 3
                    && Math.abs(p.y() - position.y()) <= 3
                    && Math.abs(p.z() - position.z()) <= 3) {
                remember(position, new Hit(now, material, false));
                add(1, now);
                return true;
            }
        }
        return false;
    }

    private void remember(Vec3 position, Hit hit) {
        recent.putLast(position, hit);
        if (recent.size() > 128) recent.pollFirstEntry();
    }

    boolean bulk(long amount, long now) {
        expire(now);
        if (amount < 1 || amount > 1000) return false;
        if (count == 0) start = now;
        deadline = now + 10_000;
        add(amount, now);
        return true;
    }

    private void add(long amount, long now) {
        count += amount;
        if (count >= 200 && cappedAt < 0) cappedAt = (now - start) / 1000;
    }

    Optional<Ended> expire(long now) {
        return now >= deadline ? end(now) : Optional.empty();
    }

    Optional<Ended> end(long now) {
        if (count == 0) return Optional.empty();
        var result = new Ended(count, (Math.min(now, deadline) - start) / 1000, cappedAt >= 0);
        count = 0;
        cappedAt = -1;
        recent.clear();
        return Optional.of(result);
    }

    long blocks(long now) { return now < deadline ? count : 0; }
    long tenths(long now) { return count == 0 ? 0 : Math.max(0, deadline - now + 99) / 100; }
    long maxSeconds(long now) { return now < deadline ? cappedAt : -1; }
    int positions(long now) { return now < deadline ? recent.size() : 0; }
}
