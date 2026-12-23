package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** Ownership is a distance estimate. The tag has no owner, and the boss can vanish during demons. */
final class PillarWatch {
    /**
     * Source: SkyHanni FirePillarDisplay.kt ("2s 8 hits"), Skyblocker FirePillarAnnouncer.java (any hit count,
     * whole name); OBSERVED. Counts below 8 and "1 hit" are our reading of a falling count: playtest them.
     */
    static final TextPattern PILLAR = TextPattern.anchored("mob.combat.fire_pillar", " hit",
            "(?<seconds>[0-7](?:\\.\\d{1,2})?)s (?<hits>\\d{1,2}) hits?", "2s 8 hits", "7s 8 hits", "6.5s 8 hits", "3s 2 hits", "1s 1 hit");

    record Pillar(int id, Vec3 position, double seconds, long hits, double distance, boolean own, boolean behind) {
        boolean urgent() { return seconds <= 2 || behind; }
        boolean broken() { return hits == 0 || seconds > 1; }
    }

    record Snapshot(List<Pillar> active, List<Pillar> ended) {}

    private record Reading(NameTag tag, double shown, long hits, Instant changed, Instant seen, double distance,
                           boolean own) {
        Pillar at(Instant now, long pace) {
            double elapsed = Math.clamp(Duration.between(changed, now).toMillis(), 0, 1000) / 1000.0;
            double left = Math.max(0, Math.round((shown - elapsed) * 10) / 10.0);
            return new Pillar(tag.id(), tag.position(), left, hits, distance, own,
                    hits / Math.max(.1, left) > pace);
        }
    }

    private Map<Integer, Reading> readings = new LinkedHashMap<>();
    private Vec3 boss;
    private Instant lastBoss;
    long range = 16;
    long pace = 3;

    boolean empty() { return readings.isEmpty(); }

    Snapshot update(List<NameTag> tags, Optional<Vec3> ownBoss, Optional<Vec3> player, Instant now) {
        if (ownBoss.isPresent()) {
            boss = ownBoss.get();
            lastBoss = now;
        } else if (lastBoss != null && now.isAfter(lastBoss.plusSeconds(4))) {
            boss = null;
        }
        var next = new LinkedHashMap<Integer, Reading>();
        for (var tag : tags) {
            String text = tag.text();
            var match = LineMatcher.once(PILLAR, text);
            if (match == null) continue;
            double shown = Double.parseDouble(match.group("seconds"));
            long hits = Long.parseLong(match.group("hits"));
            Reading old = readings.get(tag.id());
            Instant changed = old == null || old.shown != shown ? now : old.changed;
            double distance = player.map(tag.position()::distanceTo).orElse(Double.POSITIVE_INFINITY);
            boolean own = boss == null ? distance <= range / 2.0 : boss.distanceTo(tag.position()) <= range;
            next.put(tag.id(), new Reading(tag, shown, hits, changed, now, distance, own));
            if (next.size() == 8) break;
        }
        var ended = new ArrayList<Pillar>();
        for (var old : readings.values()) {
            var current = next.get(old.tag.id());
            if (old.hits == 0) continue; // Zero tags stay until removal to suppress duplicate completions.
            if (current == null) ended.add(old.at(now, pace));
            else if (current.hits == 0) ended.add(current.at(now, pace));
        }
        readings = next;
        return snapshot(now, ended);
    }

    Snapshot tick(Instant now) {
        var ended = new ArrayList<Pillar>();
        readings.values().removeIf(r -> {
            if (now.isBefore(r.seen.plusSeconds(2))) return false;
            if (r.hits > 0) ended.add(r.at(now, pace));
            return true;
        });
        return snapshot(now, ended);
    }

    private Snapshot snapshot(Instant now, List<Pillar> ended) {
        var active = readings.values().stream().filter(r -> r.hits > 0).map(r -> r.at(now, pace))
                .sorted(Comparator.comparing(Pillar::own).reversed().thenComparingDouble(Pillar::seconds)
                        .thenComparingDouble(Pillar::distance)).toList();
        return new Snapshot(active, List.copyOf(ended));
    }
}
