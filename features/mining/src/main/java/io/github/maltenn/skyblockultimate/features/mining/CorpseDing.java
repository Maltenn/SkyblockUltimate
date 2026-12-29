package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

/**
 * What the Organ Donor accessories say. Within 20 blocks of an unlooted corpse they play a note at the player, higher the
 * closer it is, so each note is one distance and notes from several spots are one place.
 *
 * <p>Pitch 1 is 20 blocks away and pitch 2 is on top of it: 20 times the root of (2 - pitch), from the notes ShaftUtils (CC0)
 * measured over 1,143 dings, half of them within 0.4 blocks and 90% within 1.4. Not measured by us yet.
 */
final class CorpseDing {
    /** Notes come every 0.55 to 1.15 seconds. After this long there is no unlooted corpse in reach. */
    static final long QUIET_MILLIS = 2500;
    private static final long KEEP_MILLIS = 45_000;
    private static final int KEEP = 24;
    private static final double REACH = 21;

    private record Reading(Vec3 feet, double blocks, long at) {}

    private final ArrayDeque<Reading> readings = new ArrayDeque<>();
    private long last;
    private boolean heard;

    static double blocks(double pitch) {
        return Math.max(0, 20 * Math.sqrt(Math.max(0, 2 - pitch)) - .4);
    }

    /** Heard at least once in this shaft, so its silence means something. */
    boolean heard() { return heard; }
    long last() { return last; }

    boolean sounding(long now) { return heard && now - last < QUIET_MILLIS; }

    OptionalDouble distance(long now) {
        return sounding(now) && !readings.isEmpty() ? OptionalDouble.of(readings.getLast().blocks()) : OptionalDouble.empty();
    }

    void hear(Vec3 feet, double pitch, long now) {
        var reading = new Reading(feet, blocks(pitch), now);
        var before = readings.peekLast();
        if (before != null) {
            double moved = before.feet().distanceTo(feet);
            // A pause, or a jump that no step explains, is another corpse.
            if (now - last > QUIET_MILLIS || Math.abs(before.blocks() - reading.blocks()) > moved + 2.5) readings.clear();
            else if (moved < .5) readings.removeLast();
        }
        readings.addLast(reading);
        while (readings.size() > KEEP || now - readings.getFirst().at() > KEEP_MILLIS) readings.removeFirst();
        last = now;
        heard = true;
    }

    /** The corpse it followed is looted: what comes next is about another one. */
    void forget() { readings.clear(); }

    int readings() { return readings.size(); }

    /** How far a place is off the readings, in blocks. */
    double off(Vec3 place) {
        if (readings.isEmpty()) return Double.POSITIVE_INFINITY;
        double sum = 0;
        for (var r : readings) {
            double d = place.distanceTo(r.feet()) - r.blocks();
            sum += d * d;
        }
        return Math.sqrt(sum / readings.size());
    }

    /** Where the notes alone put the corpse. Empty while two places would fit as well. */
    Optional<Vec3> estimate() {
        if (readings.size() < 6) return Optional.empty();
        Vec3 from = readings.getLast().feet();
        if (readings.stream().noneMatch(r -> r.feet().distanceTo(from) >= 5)) return Optional.empty();
        record Guess(Vec3 at, double off) {}
        var guesses = new ArrayList<Guess>();
        double best = Double.POSITIVE_INFINITY;
        for (double x = -REACH; x <= REACH; x += 3) {
            for (double y = -REACH; y <= REACH; y += 3) {
                for (double z = -REACH; z <= REACH; z += 3) {
                    if (x * x + y * y + z * z > REACH * REACH) continue;
                    Vec3 at = from.add(x, y, z);
                    double off = off(at);
                    best = Math.min(best, off);
                    if (off < best + 2) guesses.add(new Guess(at, off));
                }
            }
        }
        double limit = best + 2;
        guesses.removeIf(g -> g.off() >= limit);
        guesses.sort(Comparator.comparingDouble(Guess::off));
        // Neighbours in the grid end at the same place, so a few starts far apart are enough.
        var starts = new ArrayList<Vec3>();
        for (var guess : guesses) {
            if (starts.size() < 10 && starts.stream().allMatch(s -> s.distanceTo(guess.at()) > 6)) starts.add(guess.at());
        }
        var fine = starts.stream().map(this::closer).toList();
        Vec3 pick = fine.stream().min(Comparator.comparingDouble(this::off)).orElse(null);
        if (pick == null || off(pick) > 1.2) return Optional.empty();
        double enough = off(pick) + .5;
        return fine.stream().anyMatch(p -> p.distanceTo(pick) > 5 && off(p) < enough) ? Optional.empty() : Optional.of(pick);
    }

    private Vec3 closer(Vec3 at) {
        for (double step = 1.5; step >= .3; step /= 2) {
            for (boolean better = true; better;) {
                better = false;
                for (Vec3 next : List.of(at.add(step, 0, 0), at.add(-step, 0, 0), at.add(0, step, 0), at.add(0, -step, 0),
                        at.add(0, 0, step), at.add(0, 0, -step))) {
                    if (off(next) < off(at) - 1e-6) {
                        at = next;
                        better = true;
                    }
                }
            }
        }
        return at;
    }
}
