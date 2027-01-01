package io.github.maltenn.skyblockultimate.features.garden;

import java.util.*;
import java.util.function.UnaryOperator;

/** Which crop goes where on the ten by ten blocks of a Greenhouse. x runs east and z south, from the north-west block. */
record GreenhousePlan(List<Spot> spots) {
    static final int SIDE = 10;
    /** Added to the crop's number where a mutation is meant to grow by itself. */
    private static final int GROWS = 100;

    /**
     * @param size blocks along each side
     * @param grows nothing is planted here: the crop is the mutation that should appear
     */
    record Spot(int x, int z, int size, GreenhouseCrop crop, boolean grows) {
        Spot(int x, int z, GreenhouseCrop crop, boolean grows) {
            this(x, z, crop.size(), crop, grows);
        }

        boolean covers(int cx, int cz) {
            return cx >= x && cx < x + size && cz >= z && cz < z + size;
        }
    }

    /** Refuses a plan that does not fit the beds or puts two crops in one place. */
    GreenhousePlan {
        spots = List.copyOf(spots);
        if (spots.isEmpty()) throw new IllegalArgumentException("That layout is empty");
        var taken = new BitSet(SIDE * SIDE);
        for (var spot : spots) {
            if (spot.x < 0 || spot.z < 0 || spot.size < 1 || spot.x + spot.size > SIDE || spot.z + spot.size > SIDE) {
                throw new IllegalArgumentException("That layout does not fit a Greenhouse");
            }
            for (int x = spot.x; x < spot.x + spot.size; x++) {
                for (int z = spot.z; z < spot.z + spot.size; z++) {
                    if (taken.get(x * SIDE + z)) throw new IllegalArgumentException("That layout has two crops in one place");
                    taken.set(x * SIDE + z);
                }
            }
        }
    }

    /** Whether a crop is as good as the planned one here. Veilshroom needs both mushrooms, nothing else minds which. */
    boolean same(GreenhouseCrop planned, GreenhouseCrop other) {
        return planned.equals(other) || planned.same(other)
                && spots.stream().noneMatch(s -> s.grows && s.crop.item().equals("VEILSHROOM"));
    }

    private GreenhousePlan turned(UnaryOperator<Spot> move) {
        return new GreenhousePlan(spots.stream().map(move).toList());
    }

    GreenhousePlan right() {
        return turned(s -> new Spot(SIDE - s.z - s.size, s.x, s.size, s.crop, s.grows));
    }

    GreenhousePlan left() {
        return turned(s -> new Spot(s.z, SIDE - s.x - s.size, s.size, s.crop, s.grows));
    }

    GreenhousePlan mirror() {
        return turned(s -> new Spot(SIDE - s.x - s.size, s.z, s.size, s.crop, s.grows));
    }

    /** How many of each crop to plant, most first. */
    Map<GreenhouseCrop, Integer> plants() {
        return count(spots.stream().filter(s -> !s.grows).map(Spot::crop).toList());
    }

    Map<GreenhouseCrop, Integer> mutations() {
        return count(spots.stream().filter(Spot::grows).map(Spot::crop).toList());
    }

    static Map<GreenhouseCrop, Integer> count(List<GreenhouseCrop> crops) {
        var counts = new HashMap<GreenhouseCrop, Integer>();
        crops.forEach(crop -> counts.merge(crop, 1, Integer::sum));
        var sorted = new LinkedHashMap<GreenhouseCrop, Integer>();
        counts.entrySet().stream().sorted(Map.Entry.<GreenhouseCrop, Integer>comparingByValue().reversed()
                .thenComparing(e -> e.getKey().number())).forEach(e -> sorted.put(e.getKey(), e.getValue()));
        return Collections.unmodifiableMap(sorted);
    }

    /** Five characters a spot: x, z, size, and the crop in base 36. */
    String save() {
        var out = new StringBuilder(spots.size() * 5);
        for (var s : spots) {
            String crop = Integer.toString(s.crop.number() + (s.grows ? GROWS : 0), 36);
            out.append(s.x).append(s.z).append(s.size).append(crop.length() == 1 ? "0" : "").append(crop);
        }
        return out.toString();
    }

    /** Empty for text that is damaged or edited by hand. */
    static Optional<GreenhousePlan> load(String saved) {
        if (!saved.matches("(?:[0-9]{3}[0-9a-z]{2}){1,100}")) return Optional.empty();
        var spots = new ArrayList<Spot>();
        for (int i = 0; i < saved.length(); i += 5) {
            int crop = Integer.parseInt(saved.substring(i + 3, i + 5), 36);
            var known = GreenhouseCrop.number(crop % GROWS);
            if (known.isEmpty() || crop >= 2 * GROWS) return Optional.empty();
            spots.add(new Spot(saved.charAt(i) - '0', saved.charAt(i + 1) - '0', saved.charAt(i + 2) - '0',
                    known.get(), crop >= GROWS));
        }
        try {
            return Optional.of(new GreenhousePlan(spots));
        } catch (IllegalArgumentException damaged) {
            return Optional.empty();
        }
    }
}
