package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class AxeThrows {
    static final String TRAIL = "minecraft:wax_on";
    record Shot(long at, List<Vec3> trail, Set<Vec3> logs, String tree, Double predicted,
                double distance, long overlap) {}
    record Result(Shot shot, boolean newlyConfirmed, double actual) {}

    private final List<Shot> pending = new ArrayList<>();
    private record Confirmed(Shot shot, long at) {}
    private final List<Confirmed> waiting = new ArrayList<>();
    private final Map<Vec3, Long> active = new HashMap<>();
    private final Deque<Double> samples = new ArrayDeque<>();
    private final Set<Vec3> visible = Collections.unmodifiableSet(active.keySet());
    private long readyAt;

    void open(Shot shot) { pending.add(shot); }
    Set<Vec3> logs() { return visible; }
    boolean ready(long now) { return now >= readyAt; }
    long overlap(Collection<Vec3> marks) { return marks.stream().filter(active::containsKey).count(); }

    void clear() {
        pending.clear();
        waiting.clear();
        active.clear();
        readyAt = 0;
    }

    boolean expire(long now, long seconds) {
        if (!pending.isEmpty()) pending.removeIf(s -> now - s.at > 3000);
        if (!waiting.isEmpty()) waiting.removeIf(s -> now - s.at > 3000);
        return !active.isEmpty() && active.values().removeIf(at -> now - at >= seconds * 1000);
    }

    private Optional<Shot> confirm(long now, long window, java.util.function.Predicate<Shot> matches) {
        for (var it = pending.iterator(); it.hasNext();) {
            Shot shot = it.next();
            if (now < shot.at || now - shot.at > window || !matches.test(shot)) continue;
            it.remove();
            waiting.add(new Confirmed(shot, now));
            shot.logs.forEach(p -> active.put(p, now));
            readyAt = now + 1000;
            return Optional.of(shot);
        }
        return Optional.empty();
    }

    Optional<Shot> particle(ParticleSent event) {
        if (!TRAIL.equals(event.type())) return Optional.empty();
        return confirm(event.atMillis(), 1000, s -> s.trail.stream().anyMatch(p ->
                p.distanceTo(event.position()) <= 1.5));
    }

    Optional<Shot> changed(BlockChanged event) {
        if (!AxeTrees.LOGS.contains(event.from()) || event.from().equals(event.to())) return Optional.empty();
        var shot = confirm(event.atMillis(), 3000, s -> s.logs.contains(event.position()));
        active.remove(event.position());
        return shot;
    }

    Optional<Result> swing(long now, String penalty, double logs, double base) {
        if (!penalty.contains("throw")) return Optional.empty();
        if (!waiting.isEmpty()) waiting.removeIf(s -> now - s.at > 3000);
        boolean fresh = waiting.isEmpty();
        if (fresh && confirm(now, 3000, s -> true).isEmpty()) return Optional.empty();
        Shot shot = waiting.removeFirst().shot();
        if (penalty.equals("throw") && base > 0) sample(logs / base);
        return Optional.of(new Result(shot, fresh, logs));
    }

    private void sample(double value) {
        if (!Double.isFinite(value)) return;
        if (samples.size() == 5) samples.removeFirst();
        samples.add(Math.clamp(value, .05, 1.5));
    }

    double factor() {
        if (samples.isEmpty()) return .5;
        var sorted = samples.stream().sorted().toList();
        return (sorted.get((sorted.size() - 1) / 2) + sorted.get(sorted.size() / 2)) / 2;
    }

    String save() {
        var text = new StringJoiner(",");
        samples.forEach(n -> text.add(n.toString()));
        return text.toString();
    }

    void restore(String text) {
        samples.clear();
        var tokens = new StringTokenizer(text, ",");
        try {
            while (tokens.hasMoreTokens()) sample(Double.parseDouble(tokens.nextToken()));
        } catch (NumberFormatException invalid) {
            samples.clear();
        }
    }
}
