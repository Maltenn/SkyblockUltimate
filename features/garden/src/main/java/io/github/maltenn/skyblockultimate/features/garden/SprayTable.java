package io.github.maltenn.skyblockultimate.features.garden;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Crop and pest belong together even for shared materials. Pest and material: VERIFIED (live recording 2026-12-14,
 * Pest Handbook, "Attracted to Dung." on each of the fourteen; Lunar Moth adds "Can only be found in pest traps.",
 * Field Mouse says "Attracted to None."). The crop of a pest is not on that page.
 */
final class SprayTable {
    record Target(String pest, String crop, String material, String id) {}

    private static final List<Target> TARGETS = List.of(
            new Target("Fly", "Wheat", "Dung", "DUNG"),
            new Target("Beetle", "Nether Wart", "Dung", "DUNG"),
            new Target("Cricket", "Carrot", "Honey Jar", "HONEY_JAR"),
            new Target("Moth", "Cocoa Beans", "Honey Jar", "HONEY_JAR"),
            new Target("Locust", "Potato", "Plant Matter", "PLANT_MATTER"),
            new Target("Slug", "Mushroom", "Plant Matter", "PLANT_MATTER"),
            new Target("Rat", "Pumpkin", "Tasty Cheese", "CHEESE_FUEL"),
            new Target("Mite", "Cactus", "Tasty Cheese", "CHEESE_FUEL"),
            new Target("Mosquito", "Sugar Cane", "Compost", "COMPOST"),
            new Target("Earthworm", "Melon", "Compost", "COMPOST"),
            new Target("Firefly", "Moonflower", "Jelly", "JELLY"),
            new Target("Dragonfly", "Sunflower", "Jelly", "JELLY"),
            new Target("Praying Mantis", "Wild Rose", "Jelly", "JELLY"),
            new Target("Lunar Moth", "", "Moondew", "MOONDEW")); // Trap bait only, says the Pest Handbook.

    // Upgrade ids and minutes. Source: SkyHanni SprayonatorType.kt; OBSERVED
    private static final Map<String, Integer> MINUTES = Map.of(
            "SPRAYONATOR", 30, "JUICY_SPRAYONATOR", 45, "SALTY_SPRAYONATOR", 60);

    private SprayTable() {}

    static boolean isSprayonator(String id) {
        return MINUTES.containsKey(id);
    }

    static int sprayonatorMinutes(String id) {
        return MINUTES.getOrDefault(id, 30);
    }

    /** The shortest whole spray that can still have this long left. */
    static long fullSeconds(long left) {
        return MINUTES.values().stream().mapToLong(minutes -> minutes * 60L).filter(full -> full >= left).min().orElse(left);
    }

    static List<String> pestsFor(String material) {
        return TARGETS.stream().filter(t -> t.material.equalsIgnoreCase(material)).map(Target::pest).toList();
    }

    static Optional<Target> target(String name, boolean crop) {
        if (name.isBlank()) return Optional.empty();
        return TARGETS.stream().filter(t -> (crop ? t.crop : t.pest).equalsIgnoreCase(name.strip())).findFirst();
    }

    static Optional<String> idForMaterial(String material) {
        return TARGETS.stream().filter(t -> t.material.equalsIgnoreCase(material)).map(Target::id).findFirst();
    }

    static Optional<String> materialForId(String skyblockId) {
        return TARGETS.stream().filter(t -> t.id.equals(skyblockId)).map(Target::material).findFirst();
    }

    static Optional<String> materialForPest(String pest) {
        return target(pest, false).map(Target::material);
    }

    static Optional<String> materialForCrop(String crop) {
        return target(crop, true).map(Target::material);
    }
}
