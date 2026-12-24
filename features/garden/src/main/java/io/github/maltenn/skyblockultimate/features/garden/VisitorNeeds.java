package io.github.maltenn.skyblockultimate.features.garden;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What a visitor may ask for, one of these each time, before the offer has been opened. */
final class VisitorNeeds {
    private static final Map<String, List<String>> ITEMS = load();
    private static final int SHOWN = 2;

    private VisitorNeeds() {}

    private static Map<String, List<String>> load() {
        var items = new HashMap<String, List<String>>();
        try (var in = VisitorNeeds.class.getResourceAsStream("/data/garden/visitor_needs.csv")) {
            for (String row : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                if (row.startsWith("#") || row.startsWith("name,")) continue;
                int comma = row.indexOf(',');
                items.put(row.substring(0, comma), List.of(row.substring(comma + 1).split(";")));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Map.copyOf(items);
    }

    /** Empty for a visitor that is not in the table. */
    static List<String> items(String visitor) {
        return ITEMS.getOrDefault(visitor, List.of());
    }

    /** "Wheat or Carrot +1", empty when unknown. */
    static String text(String visitor) {
        var items = items(visitor);
        return String.join(" or ", items.subList(0, Math.min(SHOWN, items.size())))
                + (items.size() > SHOWN ? " +" + (items.size() - SHOWN) : "");
    }
}
