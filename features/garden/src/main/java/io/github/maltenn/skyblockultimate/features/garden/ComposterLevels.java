package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Keep partial menu updates and merge them with saved levels on identification. */
final class ComposterLevels {
    private static final List<String> NAMES = List.of("Composter Speed", "Multi Drop", "Fuel Cap",
            "Organic Matter Cap", "Cost Reduction");
    private static final List<String> KEYS = List.of("speed", "multi_drop", "fuel_cap", "matter_cap", "cost_reduction");
    private static final List<String> ROMAN = List.of("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX",
            "X", "XI", "XII", "XIII", "XIV", "XV", "XVI", "XVII", "XVIII", "XIX", "XX",
            "XXI", "XXII", "XXIII", "XXIV", "XXV");
    /** Source: SkyHanni ComposterUpgradesData.kt (level read as Roman or Arabic); OBSERVED */
    static final TextPattern UPGRADE = TextPattern.of("menu.garden.composter_upgrade",
            "(?<name>" + String.join("|", NAMES) + ")(?: (?<tier>[IVX]+|[0-9]{1,2}))?",
            "Composter Speed XII", "Multi Drop", "Fuel Cap XXV", "Organic Matter Cap IV", "Cost Reduction IX",
            "Composter Speed II", "Multi Drop III", "Fuel Cap I", "Cost Reduction V", "Composter Speed 12");

    private final Map<String, Integer> levels = new HashMap<>();
    private Tracker tracker;

    void detach() {
        tracker = null;
        levels.clear();
    }

    void attach(Tracker store) {
        if (tracker != null) {
            detach();
        }
        tracker = store;
        for (String key : KEYS) {
            store.label(key).filter(s -> s.matches("[0-9]|1[0-9]|2[0-5]"))
                    .ifPresent(s -> levels.putIfAbsent(key, Integer.parseInt(s)));
        }
        save();
    }

    boolean known() {
        return levels.size() == KEYS.size();
    }

    private void save() {
        if (tracker != null) {
            levels.forEach((key, level) -> tracker.setLabel(key, level.toString()));
        }
    }

    static int roman(String tier) {
        if (tier == null) return 0;
        return tier.chars().allMatch(Character::isDigit) ? Integer.parseInt(tier) : ROMAN.indexOf(tier);
    }

    void read(Menu menu) {
        for (var item : menu.items()) {
            var match = UPGRADE.compiled().matcher(item.name().strip());
            if (match.matches()) {
                int tier = roman(match.group("tier"));
                if (tier >= 0) {
                    levels.put(KEYS.get(NAMES.indexOf(match.group("name"))), tier);
                }
            }
        }
        save();
    }

    ComposterMath math() {
        return new ComposterMath(levels.getOrDefault("speed", 0), levels.getOrDefault("multi_drop", 0),
                levels.getOrDefault("fuel_cap", 0), levels.getOrDefault("matter_cap", 0),
                levels.getOrDefault("cost_reduction", 0));
    }
}
