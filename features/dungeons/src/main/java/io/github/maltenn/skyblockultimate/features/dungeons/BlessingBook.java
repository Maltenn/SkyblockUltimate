package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;

/** One run. Tab owns totals, chat supplies provisional increments and finder names. */
final class BlessingBook {
    record Gain(String type, int amount, int total, String player, String source) {}
    record Flash(Gain gain, long at) {}
    private record Pending(String type, int amount, long at) {}
    private record Pickup(Gain gain, int level, long at, Set<String> patterns) {}

    private Map<String, Integer> confirmed = Map.of();
    private final List<Pending> pending = new ArrayList<>();
    private final List<Pickup> recent = new ArrayList<>();
    private final Map<String, Flash> flashes = new HashMap<>();
    private Gain last;
    private boolean seen;
    private List<String> previous = List.of();

    void reset() {
        // Keep previous so an unchanged packet cannot repopulate a new run.
        confirmed = Map.of();
        pending.clear();
        recent.clear();
        flashes.clear();
        last = null;
        seen = false;
    }

    record Update(boolean changed, List<Gain> gains) {
        static final Update UNCHANGED = new Update(false, List.of());
    }

    Update poll(List<String> lines, long now) {
        if (!previous.equals(lines)) {
            previous = lines;
            return new Update(true, footer(BlessingFooter.read(lines), now));
        }
        if (!seen || pending.isEmpty()) return Update.UNCHANGED;
        int before = pending.size();
        expire(now);
        return pending.size() == before ? Update.UNCHANGED : new Update(true, List.of());
    }

    private void expire(long now) {
        if (seen) pending.removeIf(p -> now - p.at >= 5000);
        recent.removeIf(p -> now - p.at > (p.patterns.isEmpty() ? 2000 : 1500));
    }

    List<Gain> footer(BlessingFooter.Reading reading, long now) {
        var gains = new ArrayList<Gain>();
        if (reading.section()) {
            for (var entry : reading.levels().entrySet()) {
                String type = entry.getKey();
                int rise = entry.getValue() - confirmed.getOrDefault(type, 0);
                if (rise <= 0) continue;
                boolean expected = pending.removeIf(p -> p.type.equals(type));
                if (seen && !expected) {
                    var gain = new Gain(type, rise, entry.getValue(), "", "tab");
                    remember(gain, now);
                    recent.add(new Pickup(gain, rise, now, new HashSet<>()));
                    gains.add(gain);
                }
            }
            confirmed = reading.levels();
            seen = true;
        }
        expire(now);
        return gains;
    }

    Optional<Gain> found(String type, int level, String player, String pattern, long now) {
        expire(now);
        for (int i = 0; i < recent.size(); i++) {
            var pickup = recent.get(i);
            var gain = pickup.gain;
            if (!gain.type.equals(type) || pickup.patterns.contains(pattern)) continue;
            boolean tabFirst = pickup.patterns.isEmpty();
            if (!tabFirst && level != pickup.level) continue;
            pickup.patterns.add(pattern);
            if (gain.player.isEmpty() && !player.isEmpty() && last == gain) {
                last = new Gain(type, gain.amount, gain.total, player, gain.source);
            }
            if (tabFirst) recent.set(i, new Pickup(gain, level, now, pickup.patterns));
            return Optional.empty();
        }
        pending.add(new Pending(type, level, now));
        var gain = new Gain(type, level, levels().get(type), player, "chat");
        remember(gain, now);
        recent.add(new Pickup(gain, level, now, new HashSet<>(Set.of(pattern))));
        return Optional.of(gain);
    }

    private void remember(Gain gain, long now) {
        last = gain;
        flashes.put(gain.type, new Flash(gain, now));
    }

    Map<String, Integer> levels() {
        var sorted = new TreeMap<>(confirmed);
        for (var p : pending) sorted.merge(p.type, p.amount, Integer::sum);
        var result = new LinkedHashMap<String, Integer>();
        for (var type : BlessingType.values()) {
            Integer level = sorted.remove(type.label());
            if (level != null) result.put(type.label(), level);
        }
        result.putAll(sorted);
        return result;
    }

    boolean seen() { return seen; }
    boolean estimated() { return !pending.isEmpty(); }
    boolean estimated(String type) { return pending.stream().anyMatch(p -> p.type.equals(type)); }
    Gain last() { return last; }

    int flash(String type, long now, long duration) {
        Flash f = flashes.get(type);
        return f != null && now - f.at < duration ? f.gain.amount : 0;
    }
}
