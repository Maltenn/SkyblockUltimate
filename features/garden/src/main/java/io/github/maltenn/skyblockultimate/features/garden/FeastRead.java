package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.stream.Collectors;

final class FeastRead {
    private FeastRead() {}

    static final Map<String, String> ICONS = icons();

    private static Map<String, String> icons() {
        var icons = FarmingRate.TOOLS.values().stream()
                .collect(Collectors.toMap(FarmingRate.Crop::name, FarmingRate.Crop::icon));
        icons.put("Moonflower", "blue_orchid");
        return Map.copyOf(icons);
    }

    /**
     * The crop an item name stands for. Like SkyHanni CropType.getByNameOrNull, accept the
     * menu names {@code Melon Slice} and the mushroom colours as well as our short names.
     */
    static String crop(String itemName) {
        String name = itemName.strip();
        return switch (name) {
            case "Melon Slice" -> "Melon";
            case "Red Mushroom", "Brown Mushroom" -> "Mushroom";
            default -> name;
        };
    }

    private static final TitleMatch MAIN_MENU = new TitleMatch(FarmEventPatterns.MAIN);
    private static final TitleMatch ALL_MENU = new TitleMatch(FarmEventPatterns.ALL);

    static boolean isMain(Menu menu) {
        return MAIN_MENU.test(menu.title().strip());
    }

    static boolean isAll(Menu menu) {
        return ALL_MENU.test(menu.title().strip());
    }

    static List<String> current(Menu menu) {
        if (!isMain(menu)) return List.of();
        return menu.items().stream().filter(item -> item.lore().stream().map(String::strip).noneMatch(line ->
                FarmEventPatterns.OUT.compiled().matcher(line).matches()
                        || FarmEventPatterns.IN.compiled().matcher(line).matches()))
                .map(MenuItem::name).map(FeastRead::crop).filter(ICONS::containsKey).distinct().toList();
    }

    static Map<String, OptionalLong> next(Menu menu) {
        if (!isAll(menu)) return Map.of();
        Map<String, OptionalLong> result = new HashMap<>();
        for (MenuItem item : menu.items()) {
            String name = crop(item.name());
            if (!ICONS.containsKey(name)) continue;
            for (String line : item.lore()) {
                if (FarmEventPatterns.OUT.compiled().matcher(line.strip()).matches()) {
                    result.put(name, OptionalLong.empty());
                    break;
                }
                var match = FarmEventPatterns.IN.compiled().matcher(line.strip());
                if (match.matches()) {
                    var seconds = GardenTab.seconds(match.group("time"));
                    if (seconds.isPresent()) result.put(name, seconds);
                    break;
                }
            }
        }
        return Map.copyOf(result);
    }
}
