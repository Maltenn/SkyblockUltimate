package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.StringJoiner;

/** Tracks texture episodes independently of whether the player is in danger. */
final class VoltWatch {
    enum State { FRIENDLY, HOSTILE, CHARGING, UNKNOWN }
    record Volt(int headId, Vec3 position, State state, double distance, OptionalDouble chargeLeftSeconds,
                boolean guessed) {}
    record Transition(int headId, String fromTexture, State from, String toTexture, State to) {}
    record Reading(List<Volt> volts, List<Transition> transitions) {}
    record Strike(Volt volt, String texture, int votes, boolean learned) {}
    private record Pair(HeadStand head, int tag, double distance) {}

    private static final class Episode {
        String texture;
        String previous;
        long start;
        long seen;
        boolean alerted;

        Episode(String texture, long now) {
            this.texture = texture;
            start = seen = now;
        }
    }

    private final Map<Integer, Episode> heads = new HashMap<>();
    private final Map<String, State> configured = new HashMap<>();
    private final Map<String, Integer> votes = new HashMap<>();
    private final Map<String, ArrayDeque<Long>> durations = new LinkedHashMap<>();
    private final Map<String, Double> medians = new HashMap<>();
    private List<Volt> visible = List.of();
    private String leader = "";
    private boolean learn, guess, dirty;
    private double radius, fallback;

    void configure(String mappings, double radius, double seconds, boolean learn, boolean guess) {
        this.radius = radius;
        fallback = seconds;
        this.learn = learn;
        this.guess = guess;
        configured.clear();
        State state = null;
        for (String part : mappings.toLowerCase(Locale.ROOT).split("[,;]")) {
            String hash = part.strip();
            int separator = hash.indexOf('=');
            if (separator >= 0) {
                state = switch (hash.substring(0, separator).strip()) {
                    case "charging" -> State.CHARGING;
                    case "friendly" -> State.FRIENDLY;
                    case "hostile" -> State.HOSTILE;
                    default -> null;
                };
                hash = hash.substring(separator + 1).strip();
            }
            if (state != null)
                for (String token : hash.split("[|\\s]+")) if (!token.isEmpty()) configured.put(token, state);
        }
    }

    State state(String texture) {
        State own = configured.get(texture), bundled = RiftSkins.VOLT.get(texture);
        if (own != null || bundled != null) return own != null ? own : bundled;
        return learn && texture.equals(leader) && !leader.isEmpty() ? State.CHARGING : State.UNKNOWN;
    }

    private boolean chargeKnown() {
        return configured.containsValue(State.CHARGING) || state(leader) == State.CHARGING;
    }

    // A nearby unrelated skull must not claim a better match for another tag.
    private static List<HeadStand> pair(List<Mob> tags, List<HeadStand> stands) {
        List<Pair> candidates = new ArrayList<>();
        for (HeadStand stand : stands) {
            Vec3 p = stand.position();
            for (Mob tag : tags) {
                Vec3 t = tag.position();
                double dy = t.y() - p.y();
                if (dy >= 0 && dy <= 3.5 && Math.hypot(t.x() - p.x(), t.z() - p.z()) <= 1.5)
                    candidates.add(new Pair(stand, tag.id(), p.distanceTo(t)));
            }
        }
        candidates.sort(Comparator.comparingDouble(Pair::distance));
        Set<Integer> used = new HashSet<>();
        Map<Integer, HeadStand> result = new LinkedHashMap<>();
        for (Pair pair : candidates) {
            if (!result.containsKey(pair.head().id()) && used.add(pair.tag()))
                result.put(pair.head().id(), pair.head());
        }
        return List.copyOf(result.values());
    }

    Reading read(List<Mob> tags, List<HeadStand> stands, Vec3 player, long now) {
        heads.values().removeIf(e -> now - e.seen >= 5000);
        List<Transition> changes = new ArrayList<>();
        List<Volt> volts = new ArrayList<>();
        for (HeadStand stand : pair(tags, stands)) {
            String texture = stand.texture().toLowerCase(Locale.ROOT);
            Episode episode = heads.computeIfAbsent(stand.id(), ignored -> new Episode(texture, now));
            double distance = player.distanceTo(stand.position());
            State mood = state(texture);
            boolean changed = !episode.texture.equals(texture);
            if (changed) {
                State old = state(episode.texture);
                changes.add(new Transition(stand.id(), episode.texture, old, texture, mood));
                if (learn && now > episode.start && (old == State.CHARGING || old == State.UNKNOWN)) {
                    // A late strike may identify the episode that just finished.
                    var samples = durations.computeIfAbsent(episode.texture, ignored -> new ArrayDeque<>());
                    if (samples.size() == 10) samples.removeFirst();
                    samples.addLast(now - episode.start);
                    medians.remove(episode.texture);
                    dirty = true;
                }
                episode.previous = episode.texture;
                episode.texture = texture;
                episode.start = now;
                episode.alerted = false;
            }
            episode.seen = now;
            OptionalDouble countdown = OptionalDouble.empty();
            if (mood == State.CHARGING) {
                double left = length(texture) - (now - episode.start) / 1000.0;
                if (left > 0) countdown = OptionalDouble.of(left);
            }
            volts.add(new Volt(stand.id(), stand.position(), mood, distance, countdown,
                    changed && guess && mood == State.UNKNOWN && distance <= radius && !chargeKnown()));
        }
        volts.sort(Comparator.comparingDouble(Volt::distance));
        visible = List.copyOf(volts);
        return new Reading(visible, List.copyOf(changes));
    }

    boolean firstWarning(Volt volt) {
        if (volt.state() != State.CHARGING || volt.distance() > radius) return false;
        Episode episode = heads.get(volt.headId());
        if (episode.alerted) return false;
        episode.alerted = true;
        return true;
    }

    private double length(String texture) {
        var samples = durations.get(texture);
        if (!learn || samples == null || samples.isEmpty()) return fallback;
        return medians.computeIfAbsent(texture, ignored -> {
            long[] sorted = samples.stream().mapToLong(Long::longValue).sorted().toArray();
            return (sorted[(sorted.length - 1) / 2] / 2.0 + sorted[sorted.length / 2] / 2.0) / 1000;
        });
    }

    Optional<Strike> strike(Vec3 position, long at) {
        var nearest = visible.stream().min(Comparator.comparingDouble(v -> position.distanceTo(v.position())));
        if (nearest.isEmpty() || nearest.get().position().distanceTo(position) > radius + 4) return Optional.empty();
        Volt volt = nearest.get();
        Episode e = heads.get(volt.headId());
        String texture = e.texture;
        if (e.previous != null && at - e.start <= 2000 && state(texture) != State.CHARGING
                && (at < e.start || state(e.previous) == State.CHARGING || state(e.previous) == State.UNKNOWN))
            texture = e.previous;
        boolean learned = false;
        if (learn && !texture.isBlank()) {
            String before = leader;
            votes.merge(texture, 1, Integer::sum);
            elect();
            learned = !leader.isEmpty() && !leader.equals(before) && !configured.containsKey(leader)
                    && !RiftSkins.VOLT.containsKey(leader);
            dirty = true;
        }
        return Optional.of(new Strike(volt, texture, votes.getOrDefault(texture, 0), learned));
    }

    private void elect() {
        leader = "";
        int best = 1;
        for (var entry : votes.entrySet()) {
            if (entry.getValue() > best) {
                leader = entry.getKey();
                best = entry.getValue();
            } else if (entry.getValue() == best) leader = "";
        }
    }

    boolean dirty() { return dirty; }

    String label() {
        var keys = new java.util.TreeSet<>(durations.keySet());
        keys.addAll(votes.keySet());
        var rows = new StringJoiner(";");
        for (String key : keys) {
            var row = new StringJoiner(",").add(key).add(Integer.toString(votes.getOrDefault(key, 0)));
            if (durations.containsKey(key)) durations.get(key).forEach(ms -> row.add(ms.toString()));
            rows.add(row.toString());
        }
        dirty = false;
        return rows.toString();
    }

    void restore(String label) {
        votes.clear();
        durations.clear();
        medians.clear();
        heads.clear();
        visible = List.of();
        dirty = false;
        for (String row : label.split(";")) {
            String[] f = row.split(",");
            if (f.length < 2 || f.length > 12 || f[0].isBlank()) continue;
            try {
                int count = Integer.parseInt(f[1]);
                if (count > 0) votes.put(f[0], count);
                var samples = new ArrayDeque<Long>();
                for (int i = 2; i < f.length; i++) {
                    long ms = Long.parseLong(f[i]);
                    if (ms > 0) samples.add(ms);
                }
                if (!samples.isEmpty()) durations.put(f[0], samples);
            } catch (NumberFormatException ignored) {
                // Invalid saved sample.
            }
        }
        elect();
    }
}
