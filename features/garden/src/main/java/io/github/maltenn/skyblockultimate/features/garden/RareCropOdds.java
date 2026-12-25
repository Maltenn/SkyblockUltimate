package io.github.maltenn.skyblockultimate.features.garden;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** How many rare crops the worn armor should give at a farming speed. */
final class RareCropOdds {
    private record Chance(String armor, List<Double> percent) {}
    record Expected(String drop, double perHour) {}

    private static final Map<String, Chance> CHANCES = load();
    private static final List<String> EVERY_SET = List.of("FERMENTO", "HELIANTHUS");

    private RareCropOdds() {}

    private static Map<String, Chance> load() {
        try (var in = RareCropOdds.class.getResourceAsStream("/data/garden/armor_drops.csv")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(row -> !row.startsWith("#") && !row.startsWith("drop,")).map(row -> row.split(","))
                    .collect(Collectors.toMap(part -> part[0], part -> new Chance(part[1],
                            List.of(part).subList(2, 6).stream().map(Double::parseDouble).toList())));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Which rare crop a crop can drop (SkyHanni CropType.kt), empty for an unknown one. */
    static String drop(String crop) {
        return switch (crop) {
            case "Wheat", "Carrot", "Potato" -> "Cropie";
            case "Pumpkin", "Melon", "Melon Slice", "Cocoa Beans" -> "Squash";
            case "Sugar Cane", "Nether Wart", "Cactus", "Mushroom" -> "Fermento";
            case "Sunflower", "Moonflower", "Wild Rose" -> "Helianthus";
            default -> "";
        };
    }

    /** @param worn SkyBlock ids of the worn armor */
    static Optional<Expected> expected(String crop, double perSecond, List<String> worn) {
        String drop = drop(crop);
        if (drop.isEmpty() || !(perSecond > 0)) return Optional.empty();
        var chance = CHANCES.get(drop);
        long pieces = worn.stream().filter(id -> id.contains(chance.armor())
                || EVERY_SET.stream().anyMatch(id::contains)).count();
        if (pieces < 1 || pieces > chance.percent().size()) return Optional.empty();
        double hourly = chance.percent().get((int) pieces - 1) / 100 * perSecond * 3600;
        return hourly > 0 ? Optional.of(new Expected(drop, hourly)) : Optional.empty();
    }
}
