package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/** One metal on one server. Attribute a change to at most one direct break. */
final class SpreadMapMeter {
    private record Sample(int extras, boolean faces) {}
    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private record Window(Vec3 origin, long start, Set<Vec3> cleared) {}
    private final ArrayDeque<Window> pending = new ArrayDeque<>();
    private record Change(Vec3 at, long time) {}
    /** Changes without a break beside them yet: the server clears the spread blocks first. */
    private final ArrayDeque<Change> early = new ArrayDeque<>();
    private int total, faceOnly;

    void own(Vec3 p, long now) {
        var window = new Window(p, now, new HashSet<>());
        early.removeIf(c -> now < c.time() || now - c.time() > 250 || c.at().equals(p));
        boolean unclear = false;
        for (Change c : early) {
            double distance = c.at().distanceTo(p);
            if (distance <= 2) window.cleared().add(c.at());
            else unclear |= distance <= 5;
        }
        early.removeIf(c -> window.cleared().contains(c.at()));
        if (!unclear) pending.addLast(window);
    }

    void changed(Vec3 p, long now) {
        Window nearest = null;
        double range = 2;
        for (Window window : pending) {
            if (now < window.start() || now - window.start() > 250) continue;
            if (p.equals(window.origin()) || window.cleared().contains(p)) return;
            double distance = p.distanceTo(window.origin());
            if (distance <= range) {
                nearest = window;
                range = distance;
            }
        }
        if (nearest != null) {
            nearest.cleared().add(p);
            return;
        }
        if (early.size() == 64) early.removeFirst();
        early.addLast(new Change(p, now));
        pending.removeIf(w -> now >= w.start() && now - w.start() <= 250 && p.distanceTo(w.origin()) <= 5);
    }

    void cancel() {
        pending.clear();
        early.clear();
    }

    boolean expire(long now) {
        boolean updated = false;
        while (!pending.isEmpty() && now - pending.getFirst().start() > 250) {
            finish(pending.removeFirst());
            updated = true;
        }
        return updated;
    }

    private void finish(Window window) {
        if (samples.size() == 50) {
            Sample old = samples.removeFirst();
            total -= old.extras();
            if (old.faces()) faceOnly--;
        }
        boolean faces = window.cleared().stream().allMatch(p -> p.distanceTo(window.origin()) == 1);
        samples.addLast(new Sample(window.cleared().size(), faces));
        total += window.cleared().size();
        if (faces) faceOnly++;
    }

    int size() { return samples.size(); }
    int faceOnly() { return faceOnly; }
    long hundredths() { return samples.isEmpty() ? 0 : Math.round(100.0 * total / size()); }
}
