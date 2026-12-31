package io.github.maltenn.skyblockultimate.features.items;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the player fights. It decides whether an enchantment or an attribute against one kind of mob counts.
 * The mob types are those the game shows on the name tags (Minecraft Wiki, Mob Types, checked 2026-12-30), and two
 * narrower ones that perks of pets name: zombies and wolves.
 */
enum DamageTarget {
    ANYTHING("Anything", Map.of(), 0),
    CATACOMBS("Catacombs", Map.of("undead", .7, "skeletal", .4, "wither", .2), .3),
    UNDEAD("Revenant", Map.of("undead", 1.0, "zombies", 1.0), 1),
    SPIDERS("Tarantula", Map.of("arthropod", 1.0), 1),
    WOLVES("Sven", Map.of("animal", 1.0, "wolves", 1.0), 1),
    ENDER("Voidgloom", Map.of("ender", 1.0), 1),
    BLAZES("Inferno", Map.of("infernal", 1.0), 1),
    KUUDRA("Kuudra", Map.of("infernal", 1.0, "cubic", 1.0), 1),
    DRAGONS("Dragons", Map.of("ender", 1.0, "dragon", 1.0), 1),
    DIANA("Diana", Map.of("mythological", 1.0), 0),
    SEA("Sea creatures", Map.of("aquatic", 1.0), 0);

    /** The mob types each enchantment counts against, from its own text. */
    private static final Map<String, Set<String>> BOOKS = Map.of(
            "smite", Set.of("undead", "skeletal", "wither"), "bane_of_arthropods", Set.of("arthropod"),
            "cubism", Set.of("cubic"), "ender_slayer", Set.of("ender"), "smoldering", Set.of("infernal"),
            "magmarizer", Set.of("magmatic"), "impaling", Set.of("aquatic"), "dragon_hunter", Set.of("dragon"),
            "butcher", Set.of("animal"));
    /** One kind of mob among all of them, for somebody who fights everything. */
    private static final double ONE_OF_ALL = .06;

    final String label;
    private final Map<String, Double> types;
    /** How often what is hit is a boss or a miniboss. */
    private final double boss;

    DamageTarget(String label, Map<String, Double> types, double boss) {
        this.label = label;
        this.types = types;
        this.boss = boss;
    }

    /** How often a bonus against that mob type counts. */
    double share(String type) {
        if (type.equals("boss")) return this == ANYTHING ? .2 : boss;
        return this == ANYTHING ? ONE_OF_ALL : types.getOrDefault(type, 0.0);
    }

    /** What the table of enchantments says for a player who fights everything holds only for that player. */
    Map<String, Double> shares() {
        if (this == ANYTHING) return Map.of();
        var out = new HashMap<String, Double>();
        BOOKS.forEach((book, against) -> out.put(book, Math.min(1, against.stream().mapToDouble(this::share).sum())));
        return out;
    }

    static Set<String> books() {
        return BOOKS.keySet();
    }

    static Set<String> kinds() {
        var kinds = new HashSet<String>();
        for (var target : values()) kinds.addAll(target.types.keySet());
        return kinds;
    }

    static List<String> ids() {
        return java.util.Arrays.stream(values()).map(DamageTarget::id).toList();
    }

    String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    static DamageTarget of(String id) {
        for (var target : values()) if (target.id().equals(id)) return target;
        return ANYTHING;
    }
}
