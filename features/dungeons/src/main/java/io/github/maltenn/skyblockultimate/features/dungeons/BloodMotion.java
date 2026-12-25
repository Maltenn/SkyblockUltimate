package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/**
 * Heads on their way to where their mob stands up. A head is only a candidate until it moves, so no skin is needed.
 * All times are server ticks since the room opened.
 */
final class BloodMotion {
    /** A step shorter than this is not a launch. */
    private static final double STEP = 0.3;
    /** The client draws a head up to this many ticks behind, and we look every fourth. */
    private static final double SLACK = 4;
    /** A head at rest this long near its stop has landed. */
    private static final double REST = 10;
    /** The same anywhere on the way: this floor's heads stop earlier than we thought. */
    private static final double STUCK = 30;
    private static final long FORGET_MILLIS = 5000;

    /** What a read of the world is measured against. */
    record Read(long millis, double tick, boolean exact, boolean spoken, BloodTimes.Flight early, BloodTimes.Flight late) {}

    static final class Track {
        final int id;
        final Vec3 start;
        Vec3 current;
        /** Before the Watcher's line. */
        boolean early;
        private BloodTimes.Flight flight = BloodTimes.LATE;
        private double launched, landed = -1, movedAt, seenAt, slip;
        private long seen, look;
        private boolean away, present, exact, rejected, rested;
        /** Whether it was there before its first step, so that the start is the start. */
        private boolean whole;

        Track(int id, Vec3 start) {
            this.id = id;
            this.start = current = start;
        }

        boolean launched() { return away; }
        boolean flying() { return launched() && landed < 0 && present; }
        double travelled() { return current.distanceTo(start); }

        Vec3 stop() {
            double length = travelled();
            if (length < 1e-6 || length >= flight.distance()) return current;
            double k = flight.distance() / length;
            return start.add((current.x() - start.x()) * k, (current.y() - start.y()) * k, (current.z() - start.z()) * k);
        }

        double left(double tick) {
            return Math.max(0, launched + flight.ticks() - tick);
        }

        /** How far the time can be off either way, in ticks. */
        double margin() {
            return BloodTimes.SPREAD + (whole ? 0 : SLACK) + (exact ? 0 : 3) + Math.min(6, slip / 2);
        }

        private void step(Vec3 next, Read read, boolean inside) {
            boolean moved = next.distanceTo(current) > (launched() ? 0.05 : 0);
            current = next;
            double length = travelled();
            if (!launched()) {
                if (length > STEP) {
                    if (!inside) {
                        rejected = true;
                        return;
                    }
                    early = !read.spoken;
                    flight = early ? read.early : read.late;
                    double began = read.tick - length / flight.speed();
                    launched = whole ? Math.max(seenAt - SLACK, began) : began;
                    away = true;
                    movedAt = read.tick;
                    exact = read.exact;
                } else if (read.tick > seenAt) whole = true;
                return;
            }
            exact = read.exact;
            if (moved) {
                movedAt = read.tick;
                // It went on after a stop: that was lag, not the landing.
                landed = -1;
                rested = false;
            }
            if (landed >= 0) return;
            // The place tells the truth when the clock and the head disagree: lag, lost packets, a late first look.
            double expected = Math.min(flight.distance(), (read.tick - launched) * flight.speed());
            double off = (length - expected) / flight.speed();
            if (length >= flight.distance()) off = 0;
            // What we see is never ahead of the server, but it can well be behind.
            if (off > 1) launched -= off - 1;
            else if (off < -SLACK) {
                launched -= off + SLACK;
                slip -= off + SLACK;
            }
            double rest = read.tick - movedAt;
            if (rest >= REST && length >= flight.distance() * 0.8 || rest >= STUCK && length >= 1) {
                landed = movedAt;
                rested = true;
            }
        }

        private void missing(double tick) {
            if (present && launched() && landed < 0 && travelled() >= flight.distance() * 0.6) landed = (seenAt + tick) / 2;
            present = false;
        }

        /** The whole way was seen. */
        private boolean measured() { return whole && landed >= 0 && travelled() >= flight.distance() * 0.8; }
    }

    private final Map<Integer, Track> heads = new HashMap<>();
    private boolean accepting = true;
    private long looks;

    /** On their way, the first to stand up first. */
    List<Track> flying(double tick) {
        return heads.values().stream().filter(Track::flying)
                .sorted(Comparator.comparingDouble((Track t) -> t.left(tick)).thenComparingInt(t -> t.id)).toList();
    }

    Collection<Track> tracks() { return heads.values(); }

    int launches() {
        return (int) heads.values().stream().filter(Track::launched).count();
    }

    /** Whether a head took off after the Watcher's line, so he is at work again. */
    boolean resumed() {
        return heads.values().stream().anyMatch(t -> t.launched() && !t.early);
    }

    /** Blocks, only from heads that were seen lying at their stop. */
    double distance(boolean early) {
        return median(early, t -> t.rested ? t.travelled() : 0);
    }

    double ticks(boolean early) {
        return median(early, t -> t.exact ? t.landed - t.launched : 0);
    }

    private double median(boolean early, ToDoubleFunction<Track> value) {
        OptionalDouble middle = BloodBook.median(heads.values().stream()
                .filter(t -> t.early == early && t.measured()).mapToDouble(value).filter(d -> d > 0));
        return middle.orElse(0);
    }

    void stopAccepting() {
        accepting = false;
        heads.values().removeIf(t -> !t.launched());
    }

    /** @param inside whether a place belongs to the Blood room */
    void update(List<HeadStand> stands, Predicate<Vec3> inside, Read read) {
        looks++;
        int here = 0;
        for (HeadStand stand : stands) {
            Track t = heads.get(stand.id());
            if (t == null) {
                if (!accepting) continue;
                t = new Track(stand.id(), stand.position());
                t.seenAt = read.tick;
                heads.put(stand.id(), t);
            } else if (!t.rejected) t.step(stand.position(), read, inside.test(t.start));
            t.seen = read.millis;
            t.seenAt = read.tick;
            t.present = true;
            t.look = looks;
            here++;
        }
        if (here == heads.size()) return;
        heads.values().removeIf(t -> {
            if (t.look == looks) return false;
            t.missing(read.tick);
            return !t.launched() && read.millis - t.seen >= FORGET_MILLIS;
        });
    }
}
