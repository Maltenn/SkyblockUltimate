package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.StringTokenizer;
import java.util.function.Function;

final class FarmLaneBook {
    private static final int LIMIT = 4;
    private final Map<String, List<Farm>> crops = new HashMap<>();

    enum Axis {
        X, Z;

        double along(Vec3 p) { return this == X ? p.x() : p.z(); }
        double across(Vec3 p) { return this == X ? p.z() : p.x(); }
        String heading(int sign) {
            if (this == X) return sign > 0 ? "east" : "west";
            return sign > 0 ? "south" : "north";
        }
    }

    record End(Axis axis, int sign, Vec3 start, Vec3 feet, long time) {}
    record Update(Farm farm, boolean learned) {}

    private static final class History {
        final List<Double> recent = new ArrayList<>();
        Double median;

        void add(double value) {
            if (recent.size() == 5) recent.removeFirst();
            recent.add(value);
            var sorted = new ArrayList<>(recent);
            sorted.sort(null);
            int mid = sorted.size() / 2;
            median = (sorted.get(mid) + sorted.get((sorted.size() - 1) / 2)) / 2;
        }

        void write(StringJoiner out) {
            out.add(String.valueOf(recent.size()));
            for (double d : recent) out.add(String.valueOf(d));
        }

        void read(StringTokenizer in) {
            int count = Integer.parseInt(in.nextToken());
            if (count < 0 || count > 5) throw new IllegalArgumentException();
            for (int i = 0; i < count; i++) add(number(in));
        }
    }

    static final class Farm {
        final Axis axis;
        private final History low = new History();
        private final History high = new History();
        private double left = Double.POSITIVE_INFINITY;
        private double right = Double.NEGATIVE_INFINITY;
        private double bottom = Double.POSITIVE_INFINITY;
        private double top = Double.NEGATIVE_INFINITY;
        private long used;

        Farm(Axis axis) { this.axis = axis; }

        Double end(int sign) { return sign > 0 ? high.median : low.median; }

        Long length() {
            return low.median == null || high.median == null ? null : Math.round(high.median - low.median);
        }

        private void include(Vec3 p) {
            left = Math.min(left, axis.across(p));
            right = Math.max(right, axis.across(p));
            bottom = Math.min(bottom, p.y());
            top = Math.max(top, p.y());
        }

        private boolean holds(Vec3 p) {
            return axis.across(p) >= left - 4 && axis.across(p) <= right + 4
                    && p.y() >= bottom - 4 && p.y() <= top + 4
                    && (low.median == null || axis.along(p) >= low.median - 8)
                    && (high.median == null || axis.along(p) <= high.median + 8);
        }

        private String encode() {
            var out = new StringJoiner(" ").add(axis.name()).add(String.valueOf(used));
            for (double d : new double[]{left, right, bottom, top}) out.add(String.valueOf(d));
            low.write(out);
            high.write(out);
            return out.toString();
        }

        private static Farm parse(String label) {
            var in = new StringTokenizer(label);
            var farm = new Farm(Axis.valueOf(in.nextToken()));
            farm.used = Long.parseLong(in.nextToken());
            farm.left = number(in);
            farm.right = number(in);
            farm.bottom = number(in);
            farm.top = number(in);
            farm.low.read(in);
            farm.high.read(in);
            if (in.hasMoreTokens() || farm.used < 0 || farm.left > farm.right || farm.bottom > farm.top
                    || farm.low.median == null && farm.high.median == null
                    || farm.length() != null && farm.length() <= 0) throw new IllegalArgumentException();
            return farm;
        }
    }

    private static double number(StringTokenizer in) {
        double d = Double.parseDouble(in.nextToken());
        if (!Double.isFinite(d) || Math.abs(d) > 30_000_000) throw new IllegalArgumentException();
        return d;
    }

    Farm match(String crop, Axis axis, Vec3 feet) {
        Farm best = null;
        for (Farm f : crops.getOrDefault(crop, List.of())) {
            if (axis == f.axis && f.holds(feet) && (best == null || f.used > best.used)) best = f;
        }
        return best;
    }

    Update record(String crop, End e) {
        // A pass can run beyond the old end after an extension.
        Farm farm = match(crop, e.axis, e.start);
        if (farm == null) farm = match(crop, e.axis, e.feet);
        double at = e.axis.along(e.feet);
        if (farm == null || farm.end(-e.sign) != null && (at - farm.end(-e.sign)) * e.sign <= 0) {
            var farms = crops.computeIfAbsent(crop, ignored -> new ArrayList<>());
            if (farms.size() == LIMIT) farms.remove(farms.stream().min(Comparator.comparingLong(f -> f.used)).orElseThrow());
            farm = new Farm(e.axis);
            farms.add(farm);
        }
        boolean learning = farm.length() == null;
        farm.include(e.start);
        farm.include(e.feet);
        farm.used = e.time;
        (e.sign > 0 ? farm.high : farm.low).add(at);
        return new Update(farm, learning && farm.length() != null);
    }

    void forget(String crop) {
        if (crop.isEmpty()) crops.clear();
        else crops.remove(crop);
    }

    private static String key(String crop, int slot) { return "lane_" + crop + "_" + slot; }

    Map<String, String> encode() {
        var labels = new HashMap<String, String>();
        crops.forEach((crop, farms) -> {
            for (int i = 0; i < farms.size(); i++) labels.put(key(crop, i), farms.get(i).encode());
        });
        return labels;
    }

    static FarmLaneBook decode(Function<String, Optional<String>> labels) {
        var book = new FarmLaneBook();
        for (var tool : FarmingRate.TOOLS.values()) book.load(CropBlocks.key(tool.name()), labels);
        book.load("moonflower", labels);
        return book;
    }

    private void load(String crop, Function<String, Optional<String>> labels) {
        for (int i = 0; i < LIMIT; i++) {
            try {
                var label = labels.apply(key(crop, i));
                if (label.isEmpty()) continue;
                Farm farm = Farm.parse(label.get());
                crops.computeIfAbsent(crop, ignored -> new ArrayList<>()).add(farm);
            } catch (RuntimeException ignored) {
                // A damaged slot must not hide the other farms.
            }
        }
    }
}
