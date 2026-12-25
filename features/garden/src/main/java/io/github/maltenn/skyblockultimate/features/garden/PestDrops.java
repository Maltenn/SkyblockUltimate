package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** The kept drops of each pest, which of them count and which chat lines beside the kill line belong to a pest. */
final class PestDrops {
    /** Counters: this, the pest, a dot and the item id. */
    static final String COUNT = "pc.";
    static final String VALUE = "pv.";
    static final String ALL = "all";

    /** Harvest Feast ingredients that pests drop, with their pest. Names from SkyHanni RareCropTracker.kt. */
    private static final Map<String, String> FEAST = Map.ofEntries(
            Map.entry("Cornucopia", "fly"), Map.entry("Carrot Zest", "cricket"), Map.entry("Deepfries", "locust"),
            Map.entry("Aggourdian", "rat"), Map.entry("Cane Knot", "mosquito"),
            Map.entry("Melon Juice", "earthworm"), Map.entry("Cactus Flower", "mite"),
            Map.entry("Designer Coffee Beans", "moth"), Map.entry("Feastfungus", "slug"),
            Map.entry("Botroot", "beetle"), Map.entry("Salted Sunflower Seeds", "dragonfly"),
            Map.entry("Crystalized Moonlight", "firefly"), Map.entry("Floral Gelatin", "praying_mantis"));

    /** @param id the item, @param value 0 when nothing of it had a price */
    record Row(String id, String name, long count, long value) {
        String label() {
            return name + (count > 1 ? " x" + GardenHud.compact(count) : "");
        }
    }

    private PestDrops() {}

    /** The pest behind a rare crop line, only with a pest tool in hand: the same names drop while farming. */
    static Optional<String> feastPest(String item, Optional<SkyblockItem> held) {
        return held.filter(PestDrops::pestTool).map(ignored -> FEAST.get(item));
    }

    private static boolean pestTool(SkyblockItem item) {
        return VacuumRead.vacuum(item) || item.id().contains("LASSO");
    }

    static String id(Prices prices, String name) {
        return prices.idForName(name).orElseGet(() -> plain(name));
    }

    /** The id of a drop whose name no price list knew when it came. */
    private static String plain(String name) {
        return name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
    }

    private static String index(String name) {
        return "ids_" + plain(name);
    }

    /** Remembers under which ids a name was counted on this profile, for the names left out later. */
    static void remember(Tracker tracker, String name, String id) {
        String known = tracker.label(index(name)).orElse("");
        if (!List.of(known.split(",")).contains(id)) tracker.setLabel(index(name), known.isEmpty() ? id : known + "," + id);
    }

    /** Item ids of a comma-separated list of names, in any case. */
    static Set<String> skipped(Prices prices, Tracker tracker, String names) {
        var ids = new LinkedHashSet<String>();
        for (String part : names.split(",")) {
            String name = part.strip();
            if (name.isEmpty()) continue;
            ids.add(id(prices, prices.idForName(name).isPresent() ? name : title(name)));
            // Counted before the prices knew the name, maybe in an earlier session.
            ids.add(plain(name));
            if (name.toLowerCase(Locale.ROOT).endsWith(" shard")) {
                ids.add(ProductNames.shard(name.substring(0, name.length() - 6)));
            }
            tracker.label(index(name)).ifPresent(known -> ids.addAll(List.of(known.split(","))));
            for (String key : tracker.sessionCounters()) {
                if (key.startsWith("item_") && tracker.label("name_" + key.substring(5)).filter(name::equalsIgnoreCase)
                        .isPresent()) ids.add(key.substring(5));
            }
        }
        return ids;
    }

    private static String title(String name) {
        return Arrays.stream(name.split(" +")).map(word -> word.substring(0, 1).toUpperCase(Locale.ROOT)
                + word.substring(1).toLowerCase(Locale.ROOT)).collect(Collectors.joining(" "));
    }

    /** This session's drops, the most valuable first. */
    static List<Row> rows(Tracker tracker, String pest, Set<String> skipped, int limit) {
        var counts = new HashMap<String, Long>();
        var worth = new HashMap<String, Long>();
        for (String key : tracker.sessionCounters()) {
            if (!key.startsWith(COUNT)) continue;
            int dot = key.indexOf('.', COUNT.length());
            if (dot < 0 || !pest.equals(ALL) && !key.substring(COUNT.length(), dot).equals(pest)) continue;
            String item = key.substring(dot + 1);
            if (skipped.contains(item)) continue;
            counts.merge(item, Math.round(tracker.session(key)), Long::sum);
            worth.merge(item, Math.round(tracker.session(VALUE + key.substring(COUNT.length()))), Long::sum);
        }
        return counts.entrySet().stream()
                .map(entry -> new Row(entry.getKey(), tracker.label("name_" + entry.getKey()).orElse(entry.getKey()),
                        entry.getValue(), worth.get(entry.getKey())))
                .sorted(Comparator.comparingLong(Row::value).reversed().thenComparing(Row::name)).limit(limit).toList();
    }
}
