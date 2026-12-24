package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.stream.Collectors;
import java.util.stream.DoubleStream;

/** Per-profile history. Times in ms, distances in blocks. Missing observations never vote. */
final class BloodBook {
    record Room(long delay, long arrival, double first, double later, long spawn, long clear, long summons) {
        boolean complete() { return delay >= 0 && arrival >= 0 && first > 0; }

        String encode() {
            return delay + "," + arrival + "," + first + "," + later + "," + spawn + "," + clear + "," + summons;
        }

        static Room parse(String row) {
            String[] f = row.split(",", -1);
            if (f.length != 7) throw new IllegalArgumentException();
            Room r = new Room(Long.parseLong(f[0]), Long.parseLong(f[1]), Double.parseDouble(f[2]),
                    Double.parseDouble(f[3]), Long.parseLong(f[4]), Long.parseLong(f[5]), Long.parseLong(f[6]));
            if (r.delay < -1 || r.arrival < -1 || r.spawn < -1 || r.clear < 0 || r.summons < 0
                    || r.spawn > r.clear || !(r.first >= 0 && r.first <= 128 && r.later >= 0 && r.later <= 128)
                    || r.delay > 86400000 || r.arrival > r.clear || r.clear > 86400000) {
                throw new IllegalArgumentException();
            }
            return r;
        }
    }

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

    /** Whether a first landing was seen on this floor. */
    boolean measured(String floor) {
        return rooms(floor).stream().anyMatch(Room::complete);
    }

    OptionalDouble prediction(String floor, double delay) {
        var data = rooms(floor).stream().filter(Room::complete).toList();
        if (data.isEmpty()) return OptionalDouble.empty();
        double x = data.stream().mapToLong(Room::delay).average().orElseThrow();
        double y = data.stream().mapToLong(Room::arrival).average().orElseThrow();
        double variance = 0, covariance = 0;
        for (Room room : data) {
            double dx = room.delay - x;
            variance += dx * dx;
            covariance += dx * (room.arrival - y);
        }
        double estimate = data.size() >= 3 && variance > 0
                ? y + covariance / variance * (delay - x)
                : delay + median(data.stream().mapToDouble(r -> r.arrival - r.delay)).orElseThrow();
        return OptionalDouble.of(Math.max(0, estimate));
    }

    OptionalDouble distance(String floor, int wave) {
        return median(rooms(floor).stream().filter(Room::complete)
                .mapToDouble(r -> wave == 1 ? r.first : r.later).filter(d -> d > 0));
    }

    OptionalDouble typicalClear(String floor) {
        return median(rooms(floor).stream().mapToDouble(Room::clear));
    }

    OptionalDouble typicalSummons(String floor) {
        return median(rooms(floor).stream().filter(r -> r.summons > 0).mapToDouble(Room::summons));
    }

    static OptionalDouble median(DoubleStream values) {
        double[] sorted = values.sorted().toArray();
        int n = sorted.length;
        if (n == 0) return OptionalDouble.empty();
        return OptionalDouble.of((sorted[(n - 1) / 2] + sorted[n / 2]) / 2);
    }
}
