package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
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
        return hourly(drop, chance.percent().get((int) pieces - 1), perSecond);
    }

    private static Optional<Expected> hourly(String drop, double percent, double perSecond) {
        double hourly = percent / 100 * perSecond * 3600;
        return hourly > 0 ? Optional.of(new Expected(drop, hourly)) : Optional.empty();
    }

    /**
     * What the worn pieces print about themselves. A mixed set is then counted as Hypixel counts it. Pieces that print no
     * count of two or more leave it to {@link #expected}.
     */
    static Optional<Expected> printed(String crop, double perSecond, List<SkyblockItem> worn) {
        String drop = drop(crop);
        if (drop.isEmpty() || !(perSecond > 0)) return Optional.empty();
        double best = 0;
        for (var piece : worn) {
            String lore = String.join(" ", piece.lore());
            var set = RareCropPatterns.ARMOR_PIECES.compiled().matcher(lore);
            // One piece gives nothing yet, whatever chance the line above it names.
            if (!set.find() || Integer.parseInt(set.group("pieces")) < 2) continue;
            var chance = RareCropPatterns.ARMOR_CHANCE.compiled().matcher(lore);
            if (chance.find() && chance.group("drop").equals(drop)) {
                best = Math.max(best, Double.parseDouble(chance.group("chance")));
                continue;
            }
            var others = RareCropPatterns.ARMOR_COMBINES.compiled().matcher(lore);
            if (!others.find()) continue;
            int pieces = Integer.parseInt(others.group("pieces"));
            if (pieces > 0) best = Math.max(best, CHANCES.get(drop).percent().get(pieces - 1));
        }
        return best > 0 ? hourly(drop, best, perSecond)
                : expected(crop, perSecond, worn.stream().map(SkyblockItem::id).toList());
    }
}
