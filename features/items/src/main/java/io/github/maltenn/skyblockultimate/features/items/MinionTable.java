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

/**
 * Speed and storage of every minion tier from NotEnoughUpdates-REPO (MIT), before any boosts, with the main item from
 * {@link MinionFacts}.
 */
final class MinionTable {
    /**
     * @param product empty when nobody knows what it makes
     * @param harvest main items in one harvest while the player is away, 0 when nobody knows
     */
    record Minion(String id, String name, String product, double[] seconds, long[] storage, double harvest) {
        int tiers() { return seconds.length; }

        /** The main item as it lies in the storage: smelted when anything smelted is in there. */
        String product(java.util.Collection<String> stored) {
            var tool = MinionFacts.tool(id);
            return tool.isPresent() && stored.stream().anyMatch(item -> MinionFacts.raw(item).equals(tool.get().into()))
                    ? tool.get().into() : product;
        }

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
                var drops = MinionFacts.drops(f[0]);
                // The recipe's material says nothing: a Sven Minion makes no Wolf Teeth.
                boolean unknown = MinionFacts.unknown(f[0]);
                BY_NAME.put(f[1], new Minion(f[0], f[1], unknown ? "" : drops.isEmpty() ? f[2] : drops.getFirst().item(),
                        Arrays.stream(f[3].split(",")).mapToDouble(Double::parseDouble).toArray(),
                        Arrays.stream(f[4].split(",")).mapToLong(Long::parseLong).toArray(),
                        unknown ? 0 : drops.isEmpty() ? 1 : drops.getFirst().amount()));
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
