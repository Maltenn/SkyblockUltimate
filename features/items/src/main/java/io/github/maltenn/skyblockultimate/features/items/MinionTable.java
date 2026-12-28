package io.github.maltenn.skyblockultimate.features.items;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;

/** Speed, storage and product of every minion tier from NotEnoughUpdates-REPO (MIT), before any boosts. */
final class MinionTable {
    /** @param harvest main items in one harvest, 0 when nobody tells what it makes */
    record Minion(String id, String name, String product, double[] seconds, long[] storage, double harvest) {
        int tiers() { return seconds.length; }

        String key(int tier) { return id + "_" + tier; }

        /** Seconds between actions and storage at a tier, empty for one that does not exist. */
        MinionMenuReading.Stats stats(int tier) {
            return tier < 1 || tier > seconds.length ? MinionMenuReading.Stats.EMPTY
                    : new MinionMenuReading.Stats(OptionalDouble.of(seconds[tier - 1]),
                            OptionalLong.of(storage[tier - 1]));
        }
    }

    private static final Map<String, Minion> BY_NAME = new HashMap<>();

    static {
        var stream = MinionTable.class.getResourceAsStream("/data/items/minions.tsv");
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("#") || line.isBlank()) continue;
                String[] f = line.split("\t");
                BY_NAME.put(f[1], new Minion(f[0], f[1], f[2],
                        Arrays.stream(f[3].split(",")).mapToDouble(Double::parseDouble).toArray(),
                        Arrays.stream(f[4].split(",")).mapToLong(Long::parseLong).toArray(),
                        Double.parseDouble(f[5])));
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private MinionTable() {}

    static Optional<Minion> find(String name) { return Optional.ofNullable(BY_NAME.get(name)); }
    static java.util.Collection<Minion> names() { return BY_NAME.values(); }
    static int size() { return BY_NAME.size(); }
}
