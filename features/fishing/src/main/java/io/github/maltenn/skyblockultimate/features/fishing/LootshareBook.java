package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.features.fishing.RareCreatures.Ended;
import io.github.maltenn.skyblockultimate.features.fishing.SeaCreatureCatalog.Species;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;

/** Only body reads move the distance sample. A death can arrive between reads. */
final class LootshareBook {
    sealed interface Event permits Left, Entered {}
    record Left(int mobId, Species species, boolean own, double distance) implements Event {}
    record Entered(int mobId, Species species, boolean own, double distance) implements Event {}
    record Sample(int mobId, Species species, boolean own, double distance, Instant seen,
                  boolean inside, boolean damaged, double percent) {
        boolean covered() { return own || inside; }
        int priority() { return own ? 2 : damaged ? 0 : 1; }
    }
    record Verdict(Species species, boolean own, double distance, boolean inRange, Instant end, boolean received) {}

    private static final Comparator<Sample> NEAREST = Comparator.comparingDouble(Sample::distance)
            .thenComparingInt(Sample::mobId);
    private static final Comparator<Sample> PRIORITY = Comparator.comparingInt(Sample::priority).thenComparing(NEAREST);
    private final Map<Integer, Sample> last = new HashMap<>();
    private final List<Sample> visible = new ArrayList<>();
    private final List<Verdict> waiting = new ArrayList<>();
    private long seconds = 5;
    private double farthest = -1;
    private double previousRadius;
    private Integer deathId;

    void confirmSeconds(long value) { seconds = Math.clamp(value, 1, 15); }
    boolean pending() { return !waiting.isEmpty(); }
    double farthestConfirmed() { return farthest; }
    void clearBest() { farthest = -1; }
    List<Sample> visible() { return List.copyOf(visible); }
    Optional<Sample> target() { return visible.stream().min(PRIORITY); }

    List<Event> update(List<Fight> live, double radius, double hysteresis, Instant now) {
        if (now == null || live == null) return List.of();
        forget(now);
        visible.clear();
        List<Event> events = new ArrayList<>();
        for (Fight f : live) {
            if (f == null || !f.visible() || f.species() == null || !Double.isFinite(f.distance())
                    || f.distance() < 0 || f.health() == null || f.maximum() == null || f.firstHit() == null) continue;
            Sample old = last.get(f.mobId());
            if (old != null && !old.species().equals(f.species())) old = null;
            boolean damaged = f.firstHit().isPresent() || f.percent() >= 0 && f.percent() < 100
                    || old != null && old.damaged();
            boolean inside = f.distance() <= radius;
            if (old != null && radius == previousRadius) {
                inside = old.inside() ? f.distance() <= radius + hysteresis : f.distance() < radius - hysteresis;
                if (inside && !old.inside()) events.add(new Entered(f.mobId(), f.species(), f.own(), f.distance()));
                if (!inside && old.inside() && damaged && !f.own()) {
                    events.add(new Left(f.mobId(), f.species(), false, f.distance()));
                }
            }
            Sample sample = new Sample(f.mobId(), f.species(), f.own(), f.distance(), now, inside, damaged, f.percent());
            last.put(f.mobId(), sample);
            visible.add(sample);
        }
        previousRadius = radius;
        return events;
    }

    private void forget(Instant now) {
        last.values().removeIf(s -> Duration.between(s.seen(), now).getSeconds() >= 10);
        visible.removeIf(s -> !last.containsKey(s.mobId()));
    }

    // The detector knows the id on MobDied, but its Ended record carries only species and ownership.
    void died(int id) {
        deathId = id;
        visible.removeIf(s -> s.mobId() == id);
    }

    void ended(List<Ended> ends, Instant now) {
        if (now == null || ends == null) return;
        forget(now);
        Integer confirmed = deathId;
        deathId = null;
        if (ends.isEmpty()) return;
        record Group(Species species, boolean own) {}
        Map<Integer, Sample> vanished = new HashMap<>(last);
        for (Sample s : visible) vanished.remove(s.mobId());
        Map<Group, PriorityQueue<Sample>> groups = new HashMap<>();
        for (Sample s : vanished.values()) {
            if (confirmed != null && s.mobId() != confirmed) continue;
            groups.computeIfAbsent(new Group(s.species(), s.own()), ignored -> new PriorityQueue<>(NEAREST)).add(s);
        }
        for (Ended end : ends) {
            if (end == null || !"killed".equals(end.reason())) continue;
            var candidates = groups.get(new Group(end.species(), end.own()));
            if (candidates == null || candidates.isEmpty()) continue;
            Sample match = candidates.remove();
            last.remove(match.mobId());
            waiting.add(new Verdict(match.species(), match.own(), match.distance(), match.inside(), now, false));
        }
    }

    Optional<Verdict> received(Instant now) {
        if (now == null) return Optional.empty();
        var it = waiting.listIterator();
        while (it.hasNext()) {
            Verdict v = it.next();
            if (v.received() || now.isBefore(v.end())
                    || Duration.between(v.end(), now).compareTo(Duration.ofSeconds(seconds)) > 0) continue;
            Verdict confirmed = new Verdict(v.species(), v.own(), v.distance(), v.inRange(), v.end(), true);
            it.set(confirmed);
            farthest = Math.max(farthest, v.distance());
            return Optional.of(confirmed);
        }
        return Optional.empty();
    }

    List<Verdict> expire(Instant now) {
        if (now == null) return List.of();
        forget(now);
        if (!pending()) return List.of();
        List<Verdict> done = new ArrayList<>();
        waiting.removeIf(v -> {
            if (!v.received() && Duration.between(v.end(), now).getSeconds() < seconds) return false;
            done.add(v);
            return true;
        });
        return done;
    }

    void clearTracks() {
        deathId = null;
        visible.clear();
        last.clear();
        waiting.clear();
    }

    void reset() {
        clearTracks();
        clearBest();
    }
}
