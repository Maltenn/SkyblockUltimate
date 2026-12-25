package io.github.maltenn.skyblockultimate.features.mining;

import java.util.Locale;
import java.util.Map;

/**
 * What a mineshaft's sidebar code stands for. Layouts 1 and 2 of a gem are the same kind to a player, a crystal
 * shaft is another one.
 *
 * @param code the layout, such as {@code JASP_C}
 * @param name such as {@code Jasper Crystal}; the code itself for a kind added after this table
 * @param id one short word for counters, the same for every layout of the kind
 */
record ShaftKind(String code, String name, String id) {
    // Codes: SkyHanni MineshaftDetection.kt MineshaftType.
    private static final Map<String, String> NAMES = Map.ofEntries(
            Map.entry("TOPA", "Topaz"), Map.entry("SAPP", "Sapphire"), Map.entry("AMET", "Amethyst"),
            Map.entry("AMBE", "Amber"), Map.entry("JADE", "Jade"), Map.entry("TITA", "Titanium"),
            Map.entry("UMBE", "Umber"), Map.entry("TUNG", "Tungsten"), Map.entry("FAIR", "Vanguard"),
            Map.entry("RUBY", "Ruby"), Map.entry("ONYX", "Onyx"), Map.entry("AQUA", "Aquamarine"),
            Map.entry("CITR", "Citrine"), Map.entry("PERI", "Peridot"), Map.entry("JASP", "Jasper"),
            Map.entry("OPAL", "Opal"), Map.entry("LITT", "Littlefoot's Den"));

    static ShaftKind of(String code) {
        int split = code.indexOf('_');
        String stem = split < 0 ? code : code.substring(0, split);
        boolean crystal = code.endsWith("_C");
        String name = NAMES.get(stem);
        return new ShaftKind(code, name == null ? code : crystal ? name + " Crystal" : name,
                stem.toLowerCase(Locale.ROOT) + (crystal ? "_c" : ""));
    }

    /** {@code Vanguard mineshaft}, but {@code Littlefoot's Den}. */
    String title() {
        return name.endsWith("Den") ? name : name + " mineshaft";
    }

    /** Whether a comma list names this kind, by a part of its name or by its exact code. */
    boolean in(String list) {
        for (String part : list.split(",")) {
            String word = part.strip().toLowerCase(Locale.ROOT);
            if (word.isEmpty()) continue;
            if (word.equalsIgnoreCase(code) || name.toLowerCase(Locale.ROOT).contains(word)) return true;
        }
        return false;
    }
}
