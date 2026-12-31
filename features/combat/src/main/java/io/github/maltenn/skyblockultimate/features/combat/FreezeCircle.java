package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class FreezeCircle {
    record Candidate(int id, String name, Vec3 position) {}
    record Landing(int caught, long atMillis) {}

    private final Set<Integer> inside = new HashSet<>();
    private final Map<Integer, Long> until = new HashMap<>();
    private final Map<Integer, Long> seen = new HashMap<>();
    private final Set<Integer> reminded = new HashSet<>();
    private Set<String> immune = Set.of();
    private long delay, duration, again, started;
    private double radius, height;
    private Vec3 centre;
    private boolean confirmed;
    private Landing landing;
    private int lastCaught;

    void configure(long delayMs, long freezeMs, double radius, double height, long againMs) {
        if (duration != freezeMs) until.replaceAll((id, end) -> end - duration + freezeMs);
        delay = delayMs;
        duration = freezeMs;
        this.radius = radius;
        this.height = height;
        again = againMs;
    }

    void immune(Set<String> lowerCaseNames) {
        immune = Set.copyOf(lowerCaseNames);
    }

    /** Also with a word before the name: an "Empyrean Manticore" is a Manticore. */
    private boolean immune(String mob) {
        if (immune.isEmpty()) return false;
        if (immune.contains(mob.toLowerCase(Locale.ROOT))) return true;
        for (var prefix : List.of(SpecialPatterns.CORRUPTED, HighlightPatterns.MODIFIER, HighlightPatterns.ATTRIBUTE)) {
            var match = prefix.compiled().matcher(mob);
            if (match.matches() && immune.contains(match.group("name").toLowerCase(Locale.ROOT))) return true;
        }
        return false;
    }

    boolean click(Vec3 feet, long now, long readyAt) {
        if (pending() || now < readyAt) return false;
        centre = feet;
        started = now;
        confirmed = false;
        return true;
    }

    /** The game's own sounds say when it lands, which beats the setting. */
    void impactAt(long at) {
        if (pending()) started = at - delay;
    }

    /** Its own sound was heard there: the cast went through. */
    boolean heard() {
        if (!pending() || confirmed) return false;
        confirmed = true;
        return true;
    }

    boolean confirm(long now, long windowMs) {
        if (!pending() || confirmed || now < started || now - started > windowMs) return false;
        confirmed = true;
        return true;
    }

    void observe(List<Candidate> mobs, long now) {
        inside.clear();
        for (var mob : mobs) {
            if (!pending() && !until.containsKey(mob.id())) continue;
            if (immune(mob.name())) {
                until.remove(mob.id());
                continue;
            }
            if (until.containsKey(mob.id())) seen.put(mob.id(), now);
            if (!pending()) continue;
            var p = mob.position();
            double x = p.x() - centre.x(), z = p.z() - centre.z();
            if (Math.abs(p.y() - centre.y()) <= height && x * x + z * z <= radius * radius) {
                inside.add(mob.id());
            }
        }
        long impact = started + delay;
        if (pending() && now >= impact) {
            lastCaught = inside.size();
            landing = new Landing(lastCaught, impact);
            for (int id : inside) {
                until.put(id, impact + duration);
                seen.put(id, now);
                reminded.remove(id);
            }
            centre = null;
            inside.clear();
        }
        until.entrySet().removeIf(e -> e.getValue() <= now || now - seen.get(e.getKey()) > 1000);
        seen.keySet().retainAll(until.keySet());
        reminded.retainAll(until.keySet());
    }

    Set<Integer> ending(long now) {
        if (again == 0) return Set.of();
        var batch = new HashSet<Integer>();
        until.forEach((id, end) -> {
            if (end > now && end - now <= again && reminded.add(id)) batch.add(id);
        });
        return Set.copyOf(batch);
    }

    Optional<Landing> landed() {
        var result = Optional.ofNullable(landing);
        landing = null;
        return result;
    }

    boolean confirmed() { return confirmed; }
    boolean pending() { return centre != null; }
    boolean busy() { return pending() || !until.isEmpty(); }
    Vec3 centre() { return centre; }
    int lastCaught() { return lastCaught; }
    int frozenCount() { return until.size(); }
    int insideCount() { return inside.size(); }
    long impactIn(long now) { return pending() ? Math.max(0, started + delay - now) : 0; }
    Set<Integer> insideNow() { return Set.copyOf(inside); }
    Map<Integer, Long> frozen() { return Map.copyOf(until); }
    long frozenLeft(int id, long now) { return Math.max(0, until.getOrDefault(id, now) - now); }
    long soonest(long now) {
        return until.values().stream().mapToLong(end -> end - now).filter(left -> left > 0).min().orElse(0);
    }

    void clear() {
        centre = null;
        confirmed = false;
        started = lastCaught = 0;
        landing = null;
        inside.clear();
        until.clear();
        seen.clear();
        reminded.clear();
    }
}
