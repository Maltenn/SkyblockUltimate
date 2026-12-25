package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.*;

/**
 * A Turbo-Crop book above the level that the player's best contest medal in its crop lets work. The game checks the
 * medal while farming: III without one, IV with Bronze, all of it from Silver (docs/game/guides/jacobs-contests.md).
 */
record TurboCrop(String book, int level, int works) {
    private record Kind(String name, String crop) {}

    private static final Map<String, Kind> KINDS = Map.ofEntries(
            Map.entry("turbo_cactus", new Kind("Turbo-Cacti", "Cactus")),
            Map.entry("turbo_cacti", new Kind("Turbo-Cacti", "Cactus")),
            Map.entry("turbo_cane", new Kind("Turbo-Cane", "Sugar Cane")),
            Map.entry("turbo_carrot", new Kind("Turbo-Carrot", "Carrot")),
            Map.entry("turbo_coco", new Kind("Turbo-Cocoa", "Cocoa Beans")),
            Map.entry("turbo_melon", new Kind("Turbo-Melon", "Melon Slice")),
            Map.entry("turbo_moonflower", new Kind("Turbo-Moonflower", "Moonflower")),
            Map.entry("turbo_mushrooms", new Kind("Turbo-Mushrooms", "Mushroom")),
            Map.entry("turbo_potato", new Kind("Turbo-Potato", "Potato")),
            Map.entry("turbo_pumpkin", new Kind("Turbo-Pumpkin", "Pumpkin")),
            Map.entry("turbo_rose", new Kind("Turbo-Rose", "Wild Rose")),
            Map.entry("turbo_sunflower", new Kind("Turbo-Sunflower", "Sunflower")),
            Map.entry("turbo_warts", new Kind("Turbo-Warts", "Nether Wart")),
            Map.entry("turbo_wheat", new Kind("Turbo-Wheat", "Wheat")));
    private static final List<String> ROMAN = List.of("0", "I", "II", "III", "IV", "V", "VI", "VII");

    static int cap(int medal) {
        return medal <= 0 ? 3 : medal == 1 ? 4 : 7;
    }

    static List<TurboCrop> wasted(SkyblockItem item, CropMedals medals) {
        List<TurboCrop> found = null;
        for (var enchant : item.enchantments().entrySet()) {
            var kind = KINDS.get(enchant.getKey());
            if (kind == null) continue;
            var medal = medals.of(kind.crop());
            if (medal.isEmpty()) continue;
            int works = cap(medal.getAsInt());
            if (enchant.getValue() <= works || enchant.getValue() >= ROMAN.size()) continue;
            if (found == null) found = new ArrayList<>();
            found.add(new TurboCrop(kind.name(), enchant.getValue(), works));
        }
        return found == null ? List.of() : List.copyOf(found);
    }

    String title() {
        return book + " " + ROMAN.get(level);
    }

    /** What it counts as now, and the medal that makes all of it count. */
    String text() {
        return "works as " + ROMAN.get(works) + " · needs a " + (level <= cap(1) ? "Bronze" : "Silver") + " medal";
    }
}
