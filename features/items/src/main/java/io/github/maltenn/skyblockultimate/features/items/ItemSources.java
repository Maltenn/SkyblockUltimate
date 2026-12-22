package io.github.maltenn.skyblockultimate.features.items;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/** Mob drops, trades and NPC places from NotEnoughUpdates-REPO (MIT). */
final class ItemSources {
    /** @param chance as the source gives it, empty when unknown */
    record Drop(String key, long count, String chance) {
        /** From 0 to 1. Empty for an unknown chance or one that is not per kill. */
        OptionalDouble perKill() {
            if (!chance.endsWith("%")) return OptionalDouble.empty();
            try {
                return OptionalDouble.of(Double.parseDouble(chance.substring(0, chance.length() - 1)) / 100);
            } catch (NumberFormatException ignored) {
                return OptionalDouble.empty();
            }
        }
    }

    record Mob(String name, int level, String place, List<String> needs, List<Drop> drops) {
        boolean fished() { return place.equals("Fishing") || needs.stream().anyMatch(n -> n.startsWith("Fish")); }
    }

    record Trade(Drop result, Drop cost) {}
    record From(int mob, Drop drop) {}
    record Npc(String name, String island, int x, int y, int z) {}

    static final ItemSources EMPTY = new ItemSources(List.of());
    private static ItemSources bundled;

    final List<Mob> mobs = new ArrayList<>();
    private final Map<String, List<From>> drops = new HashMap<>();
    private final Map<String, List<Trade>> trades = new HashMap<>();
    private final Map<String, Npc> npcs = new HashMap<>();

    /** Read on the first use of the recipe book. */
    static ItemSources bundled() {
        if (bundled == null) {
            var stream = ItemSources.class.getResourceAsStream("/data/items/sources.tsv");
            try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                bundled = new ItemSources(reader.lines().toList());
            } catch (IOException e) {
                bundled = EMPTY;
            }
        }
        return bundled;
    }

    ItemSources(List<String> lines) {
        for (String line : lines) {
            String[] f = line.split("\t", -1);
            switch (f[0]) {
                case "M" -> {
                    var found = f[5].isEmpty() ? List.<Drop>of()
                            : java.util.Arrays.stream(f[5].split(",")).map(ItemSources::drop).toList();
                    for (Drop drop : found) {
                        drops.computeIfAbsent(drop.key(), k -> new ArrayList<>()).add(new From(mobs.size(), drop));
                    }
                    mobs.add(new Mob(f[1], Integer.parseInt(f[2]), f[3],
                            f[4].isEmpty() ? List.of() : List.of(f[4].split(" \\| ")), found));
                }
                case "T" -> {
                    var trade = new Trade(drop(f[1]), drop(f[2]));
                    trades.computeIfAbsent(trade.result().key(), k -> new ArrayList<>()).add(trade);
                }
                case "N" -> npcs.putIfAbsent(f[1], new Npc(f[1].replace(" (NPC)", ""), f[2],
                        Integer.parseInt(f[3]), Integer.parseInt(f[4]), Integer.parseInt(f[5])));
                default -> { }
            }
        }
        // Best chance first, one that is not per kill last.
        drops.values().forEach(list -> list.sort(Comparator.comparingDouble(
                (From from) -> -from.drop().perKill().orElse(0) * from.drop().count())));
    }

    private static Drop drop(String text) {
        int at = text.indexOf('@');
        String stack = at < 0 ? text : text.substring(0, at);
        int split = stack.lastIndexOf(':');
        return new Drop(stack.substring(0, split), Long.parseLong(stack.substring(split + 1)),
                at < 0 ? "" : text.substring(at + 1));
    }

    List<From> drops(String key) { return drops.getOrDefault(key, List.of()); }

    List<Trade> trades(String key) { return trades.getOrDefault(key, List.of()); }

    int count(String key) { return drops(key).size() + trades(key).size(); }

    java.util.Set<String> dropped() { return drops.keySet(); }

    java.util.Collection<List<Trade>> allTrades() { return trades.values(); }

    /** The NPC a shop recipe names, as in {@code Agnes (NPC)}. */
    Optional<Npc> npc(String where) { return Optional.ofNullable(npcs.get(where)); }
}
