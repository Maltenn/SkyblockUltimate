package io.github.maltenn.skyblockultimate.features.combat;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class SlayerLoot {
    private record Loot(String boss, String token, String common) { }

    private static final Map<String, Loot> LOOT = Map.of(
            "revenant", new Loot("Revenant Horror", "Revenant Flesh", "Foul Flesh"),
            "tarantula", new Loot("Tarantula Broodfather", "Tarantula Web", "Toxic Arrow Poison"),
            "sven", new Loot("Sven Packmaster", "Wolf Tooth", "Hamster Wheel"),
            "voidgloom", new Loot("Voidgloom Seraph", "Null Sphere", "Twilight Arrow Poison"),
            "inferno", new Loot("Inferno Demonlord", "Derelict Ashe", "Enchanted Blaze Powder"),
            "riftstalker", new Loot("Riftstalker Bloodfiend", "Covenant Seal", "Bubba Blister"));
    private static final List<String> ROMAN = List.of("", "I", "II", "III", "IV", "V");

    private SlayerLoot() { }

    static Optional<String> family(String bossWithTier) {
        int space = bossWithTier.lastIndexOf(' ');
        if (space < 1) {
            return Optional.empty();
        }
        String boss = bossWithTier.substring(0, space);
        return LOOT.keySet().stream().filter(f -> LOOT.get(f).boss.equalsIgnoreCase(boss)).findFirst();
    }

    static int tier(String bossWithTier) {
        int space = bossWithTier.lastIndexOf(' ');
        return space < 1 ? 0 : Math.max(0, ROMAN.indexOf(bossWithTier.substring(space + 1).toUpperCase(Locale.ROOT)));
    }

    static String key(String boss) {
        int tier = tier(boss);
        return tier == 0 ? "" : family(boss).map(f -> f + "_" + tier).orElse("");
    }

    static boolean validKey(String key) {
        int split = key.lastIndexOf('_');
        return split > 0 && split == key.length() - 2 && LOOT.containsKey(key.substring(0, split))
                && key.charAt(split + 1) >= '1' && key.charAt(split + 1) <= '5';
    }

    static String label(String key) {
        int split = key.lastIndexOf('_');
        return Character.toUpperCase(key.charAt(0)) + key.substring(1, split) + " "
                + ROMAN.get(Integer.parseInt(key.substring(split + 1)));
    }

    static boolean token(String family, String name) {
        return LOOT.containsKey(family) && (LOOT.get(family).token.equalsIgnoreCase(name)
                || family.equals("riftstalker") && name.equalsIgnoreCase("Coven Seal"));
    }

    static boolean counts(String family, String name, Set<String> seenDropNames) {
        return LOOT.containsKey(family) && (token(family, name) || LOOT.get(family).common.equalsIgnoreCase(name)
                || seenDropNames.contains(name));
    }
}
