package io.github.maltenn.skyblockultimate.features.social;

import java.util.Locale;

final class IslandNames {
    private IslandNames() {}

    static String name(String id) {
        return switch (id) {
            case "private_island" -> "Private Island";
            case "hub" -> "Hub";
            case "garden" -> "The Garden";
            case "farming_islands" -> "The Farming Islands";
            case "the_park" -> "The Park";
            case "galatea" -> "Galatea";
            case "torrhus_canyon" -> "Torrhus Canyon";
            case "gold_mine" -> "Golemforge";
            case "deep_caverns" -> "Deep Caverns";
            case "dwarven_mines" -> "Dwarven Mines";
            case "crystal_hollows" -> "Crystal Hollows";
            case "glacite_mineshafts" -> "Glacite Mineshafts";
            case "spiders_den" -> "Spider's Den";
            case "the_end" -> "The End";
            case "crimson_isle" -> "Crimson Isle";
            case "kuudras_hollow" -> "Kuudra's Hollow";
            case "backwater_bayou" -> "Backwater Bayou";
            case "dungeon_hub" -> "Dungeon Hub";
            case "dungeon" -> "Dungeons";
            case "jerrys_workshop" -> "Jerry's Workshop";
            case "the_rift" -> "The Rift";
            case "dark_auction" -> "Dark Auction";
            case "safari" -> "Safari";
            case "lotus_atoll" -> "Lotus Atoll";
            default -> humanise(id);
        };
    }

    private static String humanise(String id) {
        StringBuilder out = new StringBuilder();
        for (String word : id.toLowerCase(Locale.ROOT).split("_")) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word, 1, word.length());
        }
        return out.toString();
    }
}
