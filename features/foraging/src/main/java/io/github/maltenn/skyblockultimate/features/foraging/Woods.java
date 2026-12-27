package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Tentative server ids and compactor recipes, pending a live capture. */
final class Woods {
    /** @param counter its counter in the tracker */
    record Wood(String type, String name, String baseId, String enchantedId, int ratio, String icon, String counter) {
        Wood(String type, String name, String baseId, String enchantedId, int ratio, String icon) {
            this(type, name, baseId, enchantedId, ratio, icon, "logs_" + type);
        }
    }

    record Hit(Wood wood, boolean enchanted) {
        long logs(long count) {
            return count * (enchanted ? wood.ratio() : 1);
        }

        void add(Map<String, Long> totals, long count) {
            totals.merge(wood.type(), logs(count), Long::sum);
        }
    }

    static final List<Wood> ALL = List.of(
            new Wood("oak", "Oak", "LOG", "ENCHANTED_OAK_LOG", 160, "LOG"),
            new Wood("spruce", "Spruce", "LOG:1", "ENCHANTED_SPRUCE_LOG", 160, "LOG:1"),
            new Wood("birch", "Birch", "LOG:2", "ENCHANTED_BIRCH_LOG", 160, "LOG:2"),
            new Wood("jungle", "Jungle", "LOG:3", "ENCHANTED_JUNGLE_LOG", 160, "LOG:3"),
            new Wood("acacia", "Acacia", "LOG_2", "ENCHANTED_ACACIA_LOG", 160, "LOG_2"),
            new Wood("dark_oak", "Dark Oak", "LOG_2:1", "ENCHANTED_DARK_OAK_LOG", 160, "LOG_2:1"),
            new Wood("fig", "Fig", "FIG_LOG", "ENCHANTED_FIG_LOG", 160, "FIG_LOG"),
            new Wood("mangrove", "Mangrove", "MANGROVE_LOG", "ENCHANTED_MANGROVE_LOG", 160, "MANGROVE_LOG"),
            new Wood("helix", "Helix", "HELIX_LOG", "ENCHANTED_HELIX_LOG", 160, "HELIX_LOG"));

    private static final Map<String, Optional<Hit>> IDS = new HashMap<>();
    private static final Map<String, Wood> NAMES = new HashMap<>();

    static {
        for (Wood wood : ALL) {
            NAMES.put(wood.name().toLowerCase(Locale.ROOT), wood);
            for (boolean enchanted : List.of(false, true)) {
                Hit hit = new Hit(wood, enchanted);
                IDS.put(enchanted ? wood.enchantedId() : wood.baseId(), Optional.of(hit));
            }
        }
    }

    private static final Map<String, String> COUNTERS = ALL.stream().collect(
            Collectors.toUnmodifiableMap(Wood::type, Wood::counter));

    /** The counter of a type, or of every type for {@code all}. */
    static String counter(String type) {
        return type.equals("all") ? "logs" : COUNTERS.getOrDefault(type, "logs_" + type);
    }

    static Wood byType(String type) {
        return ALL.stream().filter(wood -> wood.type().equals(type)).findFirst().orElseThrow();
    }

    static Optional<Hit> byId(String id) {
        return IDS.getOrDefault(id.toUpperCase(Locale.ROOT), Optional.empty());
    }

    static Optional<Hit> byName(String name) {
        var match = ForagingPatterns.WOOD.compiled().matcher(name.strip());
        if (!match.matches()) return Optional.empty();
        Wood wood = NAMES.get(match.group("wood").toLowerCase(Locale.ROOT));
        return Optional.of(new Hit(wood, match.group("enchanted") != null));
    }

    private Woods() {}
}
