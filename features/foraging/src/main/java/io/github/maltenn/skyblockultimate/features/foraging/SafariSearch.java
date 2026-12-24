package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class SafariSearch {
    record Result(long seconds, long checked, String reason) {}

    /** A block up or down costs about two on foot: the places lie on several floors. */
    private static final double CLIMB = 2;
    /** The next place is this much farther than it was: the player goes somewhere else. */
    private static final double STRAYED = 15;

    private final long start;
    /** In the order to visit them, once {@link #planned}. */
    private List<Vec3> remaining;
    private long checked;
    private boolean planned;
    private double least;

    SafariSearch(long now, SafariSpots spots, Vec3 previous) {
        start = now;
        remaining = new ArrayList<>(spots.toSearch());
        if (previous != null) remaining.removeIf(p -> previous.distanceTo(p) <= SafariSpots.MERGE);
    }

    long seconds(long now) { return Math.max(0, now - start) / 1000; }
    /** Not empty while a place is marked. */
    List<Vec3> remaining() { return List.copyOf(remaining); }
    long left() { return remaining.size(); }

    /** What is left, the next place first: the nearest one, then a short round over the others. */
    List<Vec3> visit(Vec3 player, List<SafariSight.Tag> tags) {
        var before = List.copyOf(remaining);
        remaining.removeIf(p -> p.distanceTo(player) <= 6 && tags.stream()
                .noneMatch(t -> t.hideyho() && t.position().distanceTo(p) <= 10));
        int gone = before.size() - remaining.size();
        checked += gone;
        if (remaining.isEmpty()) return List.of();
        boolean inTurn = remaining.equals(before.subList(gone, before.size()));
        if (gone > 0) least = Double.POSITIVE_INFINITY;
        double away = remaining.getFirst().distanceTo(player);
        if (!planned || !inTurn || away > least + STRAYED) {
            plan(player);
            away = remaining.getFirst().distanceTo(player);
            least = away;
        }
        least = Math.min(least, away);
        return List.copyOf(remaining);
    }

    /** The player stands where the way to this place ends, and he is not there. */
    void check(Vec3 place) {
        if (!remaining.remove(place)) return;
        checked++;
        least = Double.POSITIVE_INFINITY;
    }

    private void plan(Vec3 from) {
        planned = true;
        var open = new ArrayList<>(remaining);
        var round = new ArrayList<Vec3>();
        Vec3 last = open.stream().min(Comparator.comparingDouble(from::distanceTo)).orElseThrow();
        while (true) {
            round.add(last);
            open.remove(last);
            if (open.isEmpty()) break;
            Vec3 here = last;
            last = Collections.min(open, Comparator.comparingDouble(p -> cost(here, p)));
        }
        shorten(round);
        remaining = round;
    }

    /** Turns stretches around while that makes the round shorter. The first place stays, and the end is free. */
    private static void shorten(List<Vec3> round) {
        for (boolean better = true; better; ) {
            better = false;
            for (int i = 1; i < round.size() - 1; i++) {
                for (int j = i + 1; j < round.size(); j++) {
                    double old = cost(round.get(i - 1), round.get(i)), turned = cost(round.get(i - 1), round.get(j));
                    if (j + 1 < round.size()) {
                        old += cost(round.get(j), round.get(j + 1));
                        turned += cost(round.get(i), round.get(j + 1));
                    }
                    if (turned < old - 1e-6) {
                        Collections.reverse(round.subList(i, j + 1));
                        better = true;
                    }
                }
            }
        }
    }

    static double cost(Vec3 a, Vec3 b) {
        double dx = a.x() - b.x(), dy = (a.y() - b.y()) * CLIMB, dz = a.z() - b.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    Result finish(long now, String reason) { return new Result(seconds(now), checked, reason); }
}
