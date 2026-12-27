package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

final class FarmStartBook {
    record Farm(String crop, String plot) {
        String key() { return CropBlocks.key(crop) + "_" + plot; }
    }
    record Start(Vec3 feet, Optional<Look> look, long time) {}
    record Stop(Vec3 feet, long time, long blocks) {}

    private final Map<Farm, List<Start>> recent = new HashMap<>();
    private final Map<Farm, Start> pins = new HashMap<>();
    private final Map<Farm, Stop> stops = new HashMap<>();

    List<Farm> farms(String crop) {
        return java.util.stream.Stream.concat(recent.keySet().stream(), pins.keySet().stream())
                .filter(f -> f.crop.equals(crop)).distinct().toList();
    }

    long latest(Farm farm) {
        var runs = recent.get(farm);
        return runs == null ? pins.get(farm).time : runs.getLast().time;
    }

    boolean pinned(Farm farm) { return pins.containsKey(farm); }
    void pin(Farm farm, Start start) { pins.put(farm, start); }
    void unpin(Farm farm) { pins.remove(farm); }
    Stop stop(Farm farm) { return stops.get(farm); }

    void forget(String crop) {
        recent.keySet().removeIf(f -> f.crop.equals(crop));
        pins.keySet().removeIf(f -> f.crop.equals(crop));
        reset(crop);
    }

    void reset(String crop) {
        stops.keySet().removeIf(f -> crop == null || f.crop.equals(crop));
    }

    boolean expire(long now, long hours) {
        return hours > 0 && stops.values().removeIf(s -> now - s.time > hours * 3_600_000);
    }

    boolean resumed(Farm farm, Vec3 feet) {
        Stop stop = stops.get(farm);
        return stop != null && stop.feet.distanceTo(feet) <= 4;
    }

    void store(Farm farm, Start start, Stop stop) {
        var history = recent.computeIfAbsent(farm, ignored -> new ArrayList<>());
        history.add(start);
        if (history.size() > 5) history.removeFirst();
        stops.put(farm, stop);
    }

    Start start(Farm farm) {
        if (pinned(farm)) return pins.get(farm);
        var history = recent.getOrDefault(farm, List.of());
        Start best = null;
        int score = 0;
        for (Start candidate : history) {
            int count = 0;
            for (Start other : history) {
                if (horizontal(candidate, other) <= 3) count++;
            }
            // Oldest first, so equal scores favor the newest run.
            if (count >= score) {
                best = candidate;
                score = count;
            }
        }
        return best;
    }

    static double horizontal(Start a, Start b) {
        return Math.hypot(a.feet.x() - b.feet.x(), a.feet.z() - b.feet.z());
    }

    Map<String, String> encode() {
        Map<String, String> labels = new HashMap<>();
        recent.forEach((farm, runs) -> labels.put("start_" + farm.key(),
                runs.stream().map(FarmStartBook::encodeStart).collect(Collectors.joining(";"))));
        pins.forEach((farm, pin) -> labels.put("pin_" + farm.key(), encodeStart(pin)));
        stops.forEach((farm, stop) -> labels.put("stop_" + farm.key(),
                point(stop.feet, stop.time) + "," + stop.blocks));
        return labels;
    }

    private static String point(Vec3 p, long time) {
        return (int) p.x() + "," + (int) p.y() + "," + (int) p.z() + "," + time;
    }

    private static String encodeStart(Start s) {
        return point(s.feet, s.time) + s.look.map(l -> "," + l.yaw() + "," + l.pitch()).orElse("");
    }

    /** A reminder needs only this crop, including when the Garden feature isn't running. */
    static Optional<String> savedPlot(String crop, Function<String, Optional<String>> read) {
        var book = new FarmStartBook();
        book.load(crop, read);
        return book.farms(crop).stream()
                .max(Comparator.comparing(book::pinned).thenComparingLong(book::latest).thenComparing(Farm::plot))
                .map(Farm::plot);
    }

    static FarmStartBook decode(Function<String, Optional<String>> read) {
        var book = new FarmStartBook();
        for (var crop : FarmingRate.TOOLS.values()) book.load(crop.name(), read);
        book.load("Moonflower", read);
        return book;
    }

    /** Where a farm's three labels are kept. */
    private record Labels(Farm farm, String start, String pin, String stop) {}
    /** Every farm there can be, by crop: the labels cannot be listed, and every island change asks for all of them. */
    private static final Map<String, List<Labels>> LABELS = new HashMap<>();

    private static List<Labels> labels(String crop) {
        List<Labels> all = new ArrayList<>();
        for (int plot = 1; plot <= 24; plot++) {
            Farm farm = new Farm(crop, Integer.toString(plot));
            String key = farm.key();
            all.add(new Labels(farm, "start_" + key, "pin_" + key, "stop_" + key));
        }
        return all;
    }

    private void load(String crop, Function<String, Optional<String>> read) {
        for (Labels labels : LABELS.computeIfAbsent(crop, FarmStartBook::labels)) {
            Farm farm = labels.farm;
            read.apply(labels.start).filter(s -> s.length() <= 512).ifPresent(text -> {
                for (String entry : fields(text, ';')) {
                    parse(entry, false).ifPresent(p -> {
                        var runs = recent.computeIfAbsent(farm, ignored -> new ArrayList<>());
                        runs.add(p.start);
                        if (runs.size() > 5) runs.removeFirst();
                    });
                }
            });
            read.apply(labels.pin).flatMap(s -> parse(s, false)).ifPresent(p -> pins.put(farm, p.start));
            read.apply(labels.stop).flatMap(s -> parse(s, true)).ifPresent(p ->
                    stops.put(farm, new Stop(p.start.feet, p.start.time, p.blocks)));
        }
    }

    private static List<String> fields(String text, char separator) {
        List<String> result = new ArrayList<>();
        int from = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) != separator) continue;
            result.add(text.substring(from, i));
            from = i + 1;
        }
        result.add(text.substring(from));
        return result;
    }

    private record Parsed(Start start, long blocks) {}

    private static Optional<Parsed> parse(String text, boolean stop) {
        if (text.length() > 100) return Optional.empty();
        var parts = fields(text, ',');
        if (stop ? parts.size() != 5 : parts.size() != 4 && parts.size() != 6) return Optional.empty();
        try {
            Vec3 feet = new Vec3(Integer.parseInt(parts.get(0)), Integer.parseInt(parts.get(1)),
                    Integer.parseInt(parts.get(2)));
            long time = Long.parseLong(parts.get(3));
            long blocks = stop ? Long.parseLong(parts.get(4)) : 1;
            if (time < 0 || blocks <= 0 || Math.abs(feet.x()) > 245 || Math.abs(feet.z()) > 245
                    || Math.abs(feet.y()) > 1024) return Optional.empty();
            Optional<Look> look = parts.size() == 6 ? Optional.of(new Look(
                    Float.parseFloat(parts.get(4)), Float.parseFloat(parts.get(5)))) : Optional.empty();
            return Optional.of(new Parsed(new Start(feet, look, time), blocks));
        } catch (IllegalArgumentException badField) {
            return Optional.empty();
        }
    }
}
