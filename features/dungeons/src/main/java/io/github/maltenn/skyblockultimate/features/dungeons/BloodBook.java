package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;
import java.util.stream.DoubleStream;

/** Per-profile history. Missing observations never vote. */
final class BloodBook {
    /**
     * Times in ms, measured in server ticks where the server's clock was known.
     *
     * @param delay from the greeting to the Watcher's line
     * @param arrival from his line until he sets off again
     * @param first blocks a head travels before the line, 0 if unknown
     * @param later the same after the line
     * @param firstTicks server ticks such a head takes, 0 if unknown
     */
    record Room(long delay, long arrival, double first, double later, long spawn, long clear, long summons,
                double firstTicks, double laterTicks) {
        boolean complete() { return delay >= 0 && arrival >= 0; }

        String encode() {
            return delay + "," + arrival + "," + first + "," + later + "," + spawn + "," + clear + "," + summons
                    + "," + firstTicks + "," + laterTicks;
        }

        static Room parse(String row) {
            String[] f = row.split(",", -1);
            // Rows of seven are older. They timed the first landing instead of the Watcher, so only the rest of them counts.
            boolean old = f.length == 7;
            if (!old && f.length != 9) throw new IllegalArgumentException();
            Room r = new Room(Long.parseLong(f[0]), old ? -1 : Long.parseLong(f[1]), old ? 0 : Double.parseDouble(f[2]),
                    old ? 0 : Double.parseDouble(f[3]), Long.parseLong(f[4]), Long.parseLong(f[5]), Long.parseLong(f[6]),
                    old ? 0 : Double.parseDouble(f[7]), old ? 0 : Double.parseDouble(f[8]));
            if (r.delay < -1 || r.arrival < -1 || r.spawn < -1 || r.clear < 0 || r.summons < 0
                    || r.spawn > r.clear || !(r.first >= 0 && r.first <= 128 && r.later >= 0 && r.later <= 128)
                    || !(r.firstTicks >= 0 && r.firstTicks <= 1000 && r.laterTicks >= 0 && r.laterTicks <= 1000)
                    || r.delay > 86400000 || r.arrival > 86400000 || r.clear > 86400000) {
                throw new IllegalArgumentException();
            }
            return r;
        }
    }

    /** He has never been seen to set off sooner after his line (OdinLegacy's table leaves him two seconds). */
    private static final long SHORT_MILLIS = 2000;

    private final Map<String, List<Room>> floors = new HashMap<>();

    void reset(String floor) { floors.remove(floor); }
    List<Room> rooms(String floor) { return floors.getOrDefault(floor, List.of()); }

    void read(String floor, String label) {
        reset(floor);
        try {
            for (String row : label.split(";", -1)) add(floor, Room.parse(row));
        } catch (IllegalArgumentException damaged) {
            reset(floor);
        }
    }

    void add(String floor, Room room) {
        var history = floors.computeIfAbsent(floor, ignored -> new ArrayList<>());
        history.add(room);
        if (history.size() > 10) history.removeFirst();
    }

    String label(String floor) {
        return rooms(floor).stream().map(Room::encode).collect(Collectors.joining(";"));
    }

    /** Whether we saw the Watcher set off on this floor. */
    boolean measured(String floor) {
        return rooms(floor).stream().anyMatch(Room::complete);
    }

    /** From the greeting until the Watcher sets off. */
    OptionalDouble usualMove(String floor) {
        return median(rooms(floor).stream().filter(Room::complete).mapToDouble(r -> r.delay + r.arrival));
    }

    /**
     * From his line until he sets off. He keeps to a time counted from the greeting, unless the line comes so late
     * that he would leave no time after it: then the shortest pause seen here.
     */
    OptionalDouble prediction(String floor, double delay) {
        var usual = usualMove(floor);
        if (usual.isEmpty()) return usual;
        double left = usual.getAsDouble() - delay;
        if (left >= SHORT_MILLIS) return OptionalDouble.of(left);
        double pause = rooms(floor).stream().filter(Room::complete).mapToLong(Room::arrival).min().orElseThrow();
        return OptionalDouble.of(Math.max(left, pause));
    }

    /** How the heads fly here. A number of our own counts once two rooms agree on it. */
    BloodTimes.Flight flight(String floor, boolean early) {
        var known = early ? BloodTimes.EARLY : BloodTimes.LATE;
        return new BloodTimes.Flight(own(floor, r -> early ? r.first : r.later).orElse(known.distance()),
                own(floor, r -> early ? r.firstTicks : r.laterTicks).orElse(known.ticks()));
    }

    private OptionalDouble own(String floor, ToDoubleFunction<Room> value) {
        double[] seen = rooms(floor).stream().mapToDouble(value).filter(d -> d >= 1).toArray();
        return seen.length < 2 ? OptionalDouble.empty() : median(DoubleStream.of(seen));
    }

    OptionalDouble typicalClear(String floor) {
        return median(rooms(floor).stream().mapToDouble(Room::clear));
    }

    static OptionalDouble median(DoubleStream values) {
        double[] sorted = values.sorted().toArray();
        int n = sorted.length;
        if (n == 0) return OptionalDouble.empty();
        return OptionalDouble.of((sorted[(n - 1) / 2] + sorted[n / 2]) / 2);
    }
}
