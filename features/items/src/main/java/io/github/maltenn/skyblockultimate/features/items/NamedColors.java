package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import io.github.maltenn.skyblockultimate.api.item.CatalogFacts;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.features.items.ColorDistance.Lab;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.UnaryOperator;

/** Colors a player can name: the six full ones, every dye, and the usual color of all other armor. */
final class NamedColors {
    private static final Map<Integer, String> TRUE = Map.of(0xFF0000, "True red", 0x00FF00, "True green", 0x0000FF, "True blue",
            0xFFFF00, "True yellow", 0x00FFFF, "True cyan", 0xFF00FF, "True magenta");
    private static final Set<String> SLOTS = Set.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS");
    private static final int MOST = 5;

    /** @param others how many more pieces have the very same color */
    record Named(int rgb, String name, int others) {
        String text() { return others == 0 ? name : name + " +" + others; }
    }

    record Match(Named color, double distance) {}

    private record Point(Named color, Lab lab) {}

    private final List<Point> points = new ArrayList<>();
    private final Map<Integer, List<Match>> known = new HashMap<>();

    /**
     * @param upgrades null without an item list
     * @param names an item's name by its id
     */
    NamedColors(ItemUpgrades upgrades, UnaryOperator<String> names) {
        var all = new LinkedHashMap<Integer, Named>();
        TRUE.forEach((rgb, name) -> all.put(rgb, new Named(rgb, name, 0)));
        for (String line : UpgradeTable.resource("dye_colors.tsv")) {
            String[] row = line.split("\t");
            int rgb = Integer.parseInt(row[2], 16);
            all.putIfAbsent(rgb, new Named(rgb, row[1], 0));
        }
        var armor = new TreeMap<Integer, List<String>>();
        if (upgrades != null) upgrades.defaultColors().forEach((id, rgb) -> {
            if (id.startsWith("STARRED_") || ColorVerdict.SEYMOUR.contains(id)
                    || upgrades.facts(id).map(CatalogFacts::category).filter(SLOTS::contains).isEmpty()) return;
            armor.computeIfAbsent(rgb, any -> new ArrayList<>()).add(names.apply(id));
        });
        armor.forEach((rgb, pieces) -> all.putIfAbsent(rgb, new Named(rgb, pieces.stream()
                .min(Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder())).orElseThrow(), pieces.size() - 1)));
        all.values().forEach(color -> points.add(new Point(color, Lab.of(color.rgb()))));
    }

    /** The nearest ones, the closest first, however far they are. */
    List<Match> closest(int rgb) {
        return known.computeIfAbsent(rgb, any -> {
            var lab = Lab.of(rgb);
            return points.stream().map(point -> new Match(point.color, point.color.rgb() == rgb ? 0 : ColorDistance.between(lab, point.lab)))
                    .sorted(Comparator.comparingDouble(Match::distance).thenComparing(match -> match.color.name())).limit(MOST).toList();
        });
    }
}
