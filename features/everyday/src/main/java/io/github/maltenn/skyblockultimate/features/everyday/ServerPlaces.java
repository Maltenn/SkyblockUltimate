package io.github.maltenn.skyblockultimate.features.everyday;

final class ServerPlaces {
    private ServerPlaces() {}

    static boolean skip(String mode) {
        return switch (mode) {
            case "dynamic", "private_island", "garden", "dungeon", "kuudra", "kuudras_hollow",
                    "mineshaft", "glacite_mineshafts" -> true;
            default -> mode.isBlank();
        };
    }

    static String name(String mode) {
        return switch (mode) {
            case "private_island", "dynamic" -> "Private Island";
            case "hub" -> "Hub";
            case "garden" -> "The Garden";
            case "farming_islands", "farming_1" -> "The Farming Islands";
            case "the_park", "foraging_1" -> "The Park";
            case "galatea", "foraging_2" -> "Galatea";
            case "torrhus_canyon", "foraging_3" -> "Torrhus Canyon";
            case "gold_mine", "mining_1" -> "Golemforge";
            case "deep_caverns", "mining_2" -> "Deep Caverns";
            case "dwarven_mines", "mining_3" -> "Dwarven Mines";
            case "crystal_hollows" -> "Crystal Hollows";
            case "glacite_mineshafts", "mineshaft" -> "Glacite Mineshafts";
            case "spiders_den", "combat_1" -> "Spider's Den";
            case "the_end", "combat_3" -> "The End";
            case "crimson_isle" -> "Crimson Isle";
            case "kuudras_hollow", "kuudra" -> "Kuudra's Hollow";
            case "backwater_bayou", "fishing_1" -> "Backwater Bayou";
            case "dungeon_hub" -> "Dungeon Hub";
            case "dungeon" -> "Dungeons";
            case "jerrys_workshop", "winter" -> "Jerry's Workshop";
            case "the_rift", "rift" -> "The Rift";
            case "dark_auction" -> "Dark Auction";
            case "safari" -> "Safari";
            case "lotus_atoll" -> "Lotus Atoll";
            default -> {
                var result = new StringBuilder();
                for (String word : mode.split("_")) {
                    if (word.isEmpty()) continue;
                    if (!result.isEmpty()) result.append(' ');
                    result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
                }
                yield result.toString();
            }
        };
    }
}
