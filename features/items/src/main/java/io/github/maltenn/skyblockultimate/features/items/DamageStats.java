package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StatPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** The player's stats as the game counts them, and what each piece adds to them. */
final class DamageStats {
    /**
     * A line of "Stats &amp; Equipment" or a tile of "Your Stats Breakdown", with the stat's icon before or behind it.
     * Source: live recording 2026-12-14 (both menus); VERIFIED
     */
    static final TextPattern TOTAL = TextPattern.of("menu.items.stat_total",
            "\\s*(?:[^\\s\\d+-]\\s+)?(?<name>Health|Defense|Strength|Crit Chance|Crit Damage|Attack Speed|Ferocity|Intelligence"
                    + "|Ability Damage)\\s+(?<value>\\d{1,3}(?:,\\d{3})+(?:\\.\\d+)?|\\d{1,9}(?:\\.\\d+)?)%?[^\\s\\d]?\\s*",
            " \uE00D Strength 1,099.55", " \uE02C Crit Chance 144%", "Crit Damage 1,205.89%", "Attack Speed 77.6%",
            "Ferocity 11.5", "Intelligence 647.38", "Ability Damage 32%", "Strength 1,099.5");
    /** Source: live recording 2026-12-14; VERIFIED */
    static final TextPattern BREAKDOWN = TextPattern.of("menu.items.stats_breakdown", "Your Stats Breakdown", "Your Stats Breakdown");
    static final List<TextPattern> ALL = List.of(TOTAL, BREAKDOWN);
    /** What everybody starts with (Minecraft Wiki, Stats). */
    private static final Map<String, Double> BASE = Map.of("crit_chance", 30.0, "crit_damage", 50.0);

    /**
     * What the player has without the weapon and the armor, so that it holds whatever they wear now.
     *
     * @param pet the name of the pet that was out, empty for none
     */
    record Body(Map<String, Double> stats, long at, String pet) {
        Body {
            stats = Map.copyOf(stats);
        }

        String encode() {
            var out = new StringBuilder("1|").append(at).append('|').append(pet.replace("|", "")).append('|');
            new TreeMap<>(stats).forEach((stat, amount) -> out.append(stat).append('=')
                    .append(String.format(Locale.ROOT, "%.2f", amount)).append(','));
            return out.toString();
        }

        static Optional<Body> decode(String text) {
            String[] c = text.split("\\|", -1);
            if (c.length != 4 || !c[0].equals("1")) return Optional.empty();
            try {
                var stats = new HashMap<String, Double>();
                for (String pair : c[3].split(",")) {
                    int cut = pair.indexOf('=');
                    if (cut <= 0) continue;
                    double value = Double.parseDouble(pair.substring(cut + 1));
                    if (!Double.isFinite(value)) return Optional.empty();
                    stats.put(pair.substring(0, cut), value);
                }
                return stats.isEmpty() ? Optional.empty() : Optional.of(new Body(stats, Long.parseLong(c[1]), c[2]));
            } catch (NumberFormatException damaged) {
                return Optional.empty();
            }
        }
    }

    private DamageStats() {
    }

    static Map<String, Double> base() {
        return BASE;
    }

    static String key(String name) {
        return name.equals("Bonus Attack Speed") ? "attack_speed" : name.toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    /** The totals a stats menu shows. Empty when it does not show all that matter for a hit. */
    static Optional<Map<String, Double>> read(Menu menu) {
        var stats = new HashMap<String, Double>();
        var match = TOTAL.compiled().matcher("");
        for (var item : menu.items()) {
            if (match.reset(item.name()).matches()) put(stats, match.group("name"), match.group("value"));
            if (!item.name().equals("Combat Stats")) continue;
            for (String line : item.lore()) if (match.reset(line).matches()) put(stats, match.group("name"), match.group("value"));
        }
        return stats.containsKey("strength") && stats.containsKey("crit_damage") && stats.containsKey("crit_chance")
                ? Optional.of(stats) : Optional.empty();
    }

    private static void put(Map<String, Double> stats, String name, String value) {
        stats.putIfAbsent(key(name), Double.parseDouble(value.replace(",", "")));
    }

    /** Everything a piece adds, with its books, reforge and gems. Outside dungeons. */
    static Map<String, Double> full(SkyblockItem item) {
        var stats = new HashMap<String, Double>();
        var match = StatPatterns.STAT.compiled().matcher("");
        for (String line : item.lore()) {
            if (line.indexOf(':') < 0 || !match.reset(line.strip()).matches()) continue;
            String value = match.group("value").replace(",", "").replaceAll("[+%s]", "");
            stats.putIfAbsent(key(match.group("name")), Double.parseDouble(value));
        }
        return stats;
    }

    static Map<String, Double> sum(Collection<SkyblockItem> items) {
        var stats = new HashMap<String, Double>();
        for (var item : items) full(item).forEach((stat, amount) -> stats.merge(stat, amount, Double::sum));
        return stats;
    }

    /** @param worn what was worn and held while the menu was open */
    static Body body(Map<String, Double> totals, Collection<SkyblockItem> worn, long now, String pet) {
        var gear = sum(worn);
        var stats = new HashMap<String, Double>();
        // Weapon damage is no stat of the player's.
        totals.forEach((stat, amount) -> stats.put(stat, Math.max(0, amount - gear.getOrDefault(stat, 0.0))));
        return new Body(stats, now, pet);
    }
}
