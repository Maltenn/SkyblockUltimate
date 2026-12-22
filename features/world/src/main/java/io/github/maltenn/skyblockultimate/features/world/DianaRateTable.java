package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

record DianaRateTable(List<Creature> creatures, List<Drop> drops) {
    static final DianaRateTable TABLE = load();

    record Creature(String name, int weight, Rarity minimum, boolean elusive) {
        boolean unlocked(Rarity griffin) {
            return griffin.compareTo(minimum) >= 0;
        }
    }

    record Drop(DianaMagicReward reward, Creature creature, Map<Rarity, Double> base) {}

    private static DianaRateTable load() {
        var creatures = new LinkedHashMap<String, Creature>();
        var drops = new ArrayList<Drop>();
        var tiers = List.of(Rarity.EPIC, Rarity.LEGENDARY, Rarity.MYTHIC);
        try (var in = DianaRateTable.class.getResourceAsStream("/data/world/diana_rates.csv")) {
            var csv = new String(Objects.requireNonNull(in).readAllBytes(), StandardCharsets.UTF_8);
            for (String row : csv.lines().toList()) {
                if (row.isBlank() || row.startsWith("#")) continue;
                var f = row.split(",", -1);
                switch (f[0]) {
                    case "creature" -> creatures.put(f[1], new Creature(f[1], Integer.parseInt(f[2]),
                            Rarity.parse(f[3]).orElseThrow(), Boolean.parseBoolean(f[4])));
                    case "drop" -> {
                        var base = new EnumMap<Rarity, Double>(Rarity.class);
                        for (int i = 0; i < tiers.size(); i++)
                            if (!f[i + 3].isEmpty()) base.put(tiers.get(i), Double.valueOf(f[i + 3]));
                        var reward = Arrays.stream(DianaMagicReward.values())
                                .filter(r -> r.key.equals(f[1])).findFirst().orElseThrow();
                        drops.add(new Drop(reward, Objects.requireNonNull(creatures.get(f[2])), Map.copyOf(base)));
                    }
                    default -> throw new IllegalArgumentException(row);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return new DianaRateTable(List.copyOf(creatures.values()), List.copyOf(drops));
    }
}
