package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.features.dungeons.TeleportPads.*;
import java.util.*;

final class TeleportLog {
    // Reverse destinations are inferred, never proof of a jump to the end.
    static final boolean PAIRED = true;
    enum Source { JUMP, LOOK, LAST_PAD }
    record Answer(Optional<Pad> pad, Source source, boolean exact, int candidates) {}

    private final boolean paired;
    private final Map<Pad, Pad> observed = new HashMap<>();
    private final Map<Pad, Pad> reverse = new HashMap<>();
    private final Set<Pad> used = new HashSet<>();
    private final List<Set<Pad>> rays = new ArrayList<>();
    private final Set<Pad> stood = new LinkedHashSet<>();
    private Layout layout;
    private int jumps;
    private Set<Pad> candidates = Set.of();

    TeleportLog(Layout layout) {
        this(layout, PAIRED);
    }

    TeleportLog(Layout layout, boolean paired) {
        this.layout = layout;
        this.paired = paired;
    }

    void layout(Layout next) {
        layout = next;
    }

    boolean stand(Pad pad) {
        return stood.add(pad) && layout.centre().contains(pad);
    }

    Optional<Pad> start() {
        if (layout.start() != null) return Optional.of(layout.start());
        return stood.stream().filter(layout.centre()::contains).findFirst();
    }

    Optional<Pad> end() {
        return start().flatMap(first -> layout.centre().stream().filter(p -> !p.equals(first)).findFirst());
    }

    void jump(Pad from, Pad to) {
        stand(from);
        observed.put(from, to);
        if (paired) reverse.put(to, from);
        used.add(from);
        used.add(to);
        jumps++;
    }

    Optional<Pad> destination(Pad pad) {
        return Optional.ofNullable(observed.getOrDefault(pad, reverse.get(pad)));
    }

    void look(Pad arrival, List<Pad> along) {
        var ray = new HashSet<>(along);
        ray.remove(arrival);
        if (!ray.isEmpty()) rays.add(Set.copyOf(ray));
    }

    /** The pad to take in the cell of {@code at} when the answer is in another one. */
    Optional<Pad> next(Pad at, double yaw, Answer answer) {
        if (layout.centre().contains(at)) return Optional.empty();
        var cell = layout.pads().stream()
                .filter(p -> !p.equals(at) && !layout.centre().contains(p) && TeleportPads.sameCell(p, at)).toList();
        if (answer.pad().filter(p -> p.equals(at) || cell.contains(p)).isPresent()) return Optional.empty();
        // A pad already seen to lead there, then one that may be the answer, then the one most in view.
        return answer.pad().flatMap(goal -> cell.stream().filter(p -> destination(p)
                        .filter(to -> TeleportPads.sameCell(to, goal)).isPresent()).findFirst())
                .or(() -> cell.stream().filter(p -> !used.contains(p))
                        .min(Comparator.comparing((Pad p) -> !candidates.contains(p))
                                .thenComparingDouble(p -> turn(at, p, yaw))));
    }

    private static double turn(Pad from, Pad to, double yaw) {
        double angle = Math.toDegrees(Math.atan2(from.x() - to.x(), to.z() - from.z()));
        return Math.abs(Math.IEEEremainder(angle - yaw, 360));
    }

    Set<Pad> used() { return Set.copyOf(used); }
    int jumps() { return jumps; }
    Set<Pad> candidates() { return candidates; }

    private Set<Pad> unused() {
        var left = new HashSet<>(layout.pads());
        left.removeAll(layout.centre());
        left.removeAll(used);
        return left;
    }

    int padsLeft() { return unused().size(); }

    Answer answer() { return answer(true); }

    Answer answer(boolean facing) {
        candidates = Set.of();
        var end = end();
        for (var entry : observed.entrySet()) {
            if (end.isPresent() && entry.getValue().equals(end.get()))
                return new Answer(Optional.of(entry.getKey()), Source.JUMP, true, 1);
        }
        var left = unused();
        if (facing) {
            // A unanimous maximum is the intersection. Keep ties visible even on disagreement.
            var votes = new HashMap<Pad, Integer>();
            int total = 0;
            for (var ray : rays) {
                if (Collections.disjoint(ray, left)) continue;
                total++;
                for (var p : ray) if (left.contains(p)) votes.merge(p, 1, Integer::sum);
            }
            if (!votes.isEmpty()) {
                int best = Collections.max(votes.values());
                votes.values().removeIf(count -> count < best);
                candidates = Set.copyOf(votes.keySet());
                if (candidates.size() == 1)
                    return new Answer(candidates.stream().findFirst(), Source.LOOK, best == total && best >= 2, 1);
                return new Answer(Optional.empty(), Source.LOOK, false, candidates.size());
            }
        }
        if (left.size() == 1) return new Answer(left.stream().findFirst(), Source.LAST_PAD, true, 1);
        return new Answer(Optional.empty(), null, false, 0);
    }
}
