package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.setting.Setting;

/** What a catch is, for the sums per kind in the profit and for leaving a whole kind out. */
enum CatchGroup {
    COINS("Coins", null),
    FISH("Fish", FishingTracker.COUNT_FISH),
    /** Trophy Fish and Trophy Frogs. */
    TROPHIES("Trophies", FishingTracker.COUNT_TROPHIES),
    CREATURES("Creature drops", FishingTracker.COUNT_CREATURES),
    SHARDS("Shards", FishingTracker.COUNT_SHARDS),
    GEAR("Gear", FishingTracker.COUNT_GEAR),
    OTHER("Other", FishingTracker.COUNT_OTHER);

    final String label;
    final String counter;
    private final Setting<Boolean> setting;

    CatchGroup(String label, Setting<Boolean> setting) {
        this.label = label;
        this.setting = setting;
        counter = "group." + label;
    }

    /** Whether it is part of the profit. Coins always are. */
    boolean counted(io.github.maltenn.skyblockultimate.api.setting.Settings settings) {
        return setting == null || settings.get(setting);
    }

    static CatchGroup of(String key) {
        if (key.startsWith("SHARD_")) return SHARDS;
        if (TrophyInventory.fillet(key) > 0) return TROPHIES;
        return switch (FishingLoot.kind(key).orElse(null)) {
            case null -> OTHER;
            case COMMON -> OTHER;
            case GEAR -> GEAR;
            case DROP -> CREATURES;
            case FISH -> trophyFrog(key) ? TROPHIES : FISH;
        };
    }

    /** Only the frogs come in bronze: Magmafish and Lotus have a silver and a gold one too. */
    private static boolean trophyFrog(String key) {
        int tier = key.lastIndexOf('_');
        return tier > 0 && FishingLoot.kind(key.substring(0, tier) + "_BRONZE").isPresent();
    }
}
