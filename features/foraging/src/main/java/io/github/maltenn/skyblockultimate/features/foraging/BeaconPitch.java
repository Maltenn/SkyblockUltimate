package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** One attribution window across both sets, so a note never votes twice. */
final class BeaconPitch {
    record Answer(String pitch, String confidence, String direction) {}
    private record Move(long at, BeaconPitch beat, boolean own, String name) {}
    private record Note(long at, float value) {}
    private static final int WINDOW = 120;
    private static final Answer WAIT = new Answer(null, "listening", "");
    private final ArrayDeque<Float> votes = new ArrayDeque<>();
    private final Map<String, Float> points;

    BeaconPitch() {
        this(new TreeMap<>());
    }

    BeaconPitch(Map<String, Float> points) {
        this.points = points;
    }

    static final class Window {
        private final ArrayDeque<Move> moves = new ArrayDeque<>();
        private final ArrayDeque<Note> notes = new ArrayDeque<>();

        void move(long at, BeaconPitch beat, boolean own, String name) {
            moves.add(new Move(at, beat, own, name));
        }

        void hear(long at, float pitch) {
            if (Float.isFinite(pitch) && pitch > 0) notes.add(new Note(at, pitch));
        }

        // Wait for possible later, closer menu updates before committing a note.
        boolean flush(long now) {
            boolean changed = false;
            while (!notes.isEmpty() && notes.getFirst().at + WINDOW <= now) {
                Note note = notes.removeFirst();
                List<Move> closest = new ArrayList<>();
                long distance = WINDOW;
                for (Move move : moves) {
                    long d = Math.abs(move.at - note.at);
                    if (d > distance) continue;
                    if (d < distance) closest.clear();
                    closest.add(move);
                    distance = d;
                }
                if (!closest.isEmpty()) changed |= attribute(closest, note.value);
            }
            while (!moves.isEmpty() && moves.getFirst().at < now - 2 * WINDOW) moves.removeFirst();
            return changed;
        }

        private boolean attribute(List<Move> closest, float value) {
            Move first = closest.getFirst();
            if (closest.size() == 1 && first.own) {
                if (first.name == null) return false;
                first.beat.points.put(first.name, value);
                return true;
            }
            Move target = null;
            for (Move move : closest) {
                if (move.own) {
                    if (move.name == null || !move.beat.points.containsKey(move.name)
                            || same(move.beat.points.get(move.name), value)) return false;
                } else if (target == null) {
                    target = move;
                } else {
                    return false;
                }
            }
            if (target == null) return false;
            var votes = target.beat.votes;
            if (votes.size() == 5) votes.removeFirst();
            votes.add(value);
            return true;
        }
    }

    private static boolean same(float a, float b) {
        return Math.abs(a - b) <= 0.02;
    }

    Answer answer(String current) {
        if (current == null || votes.isEmpty()) return WAIT;
        int half = votes.size() / 2;
        String winner = null;
        for (var entry : points.entrySet()) {
            if (votes.stream().filter(v -> same(v, entry.getValue())).count() > half) {
                if (winner != null) return WAIT;
                winner = entry.getKey();
            }
        }
        if (winner != null) return new Answer(winner, "heard", "");
        Float own = points.get(current);
        if (own == null) return WAIT;
        if (votes.stream().filter(v -> v > own + 0.02).count() > half) return new Answer(null, "direction", "higher");
        if (votes.stream().filter(v -> v < own - 0.02).count() > half) return new Answer(null, "direction", "lower");
        return WAIT;
    }

    String saved() {
        return points.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining(","));
    }

    void restore(String saved) {
        for (String entry : saved.split(",")) {
            String[] pair = entry.split("=", -1);
            if (pair.length != 2 || !BeaconCycle.PITCHES.contains(pair[0])) continue;
            try {
                float value = Float.parseFloat(pair[1]);
                if (Float.isFinite(value) && value > 0) points.put(pair[0], value);
            } catch (NumberFormatException ignored) {
                // Ignore damaged labels.
            }
        }
    }
}
