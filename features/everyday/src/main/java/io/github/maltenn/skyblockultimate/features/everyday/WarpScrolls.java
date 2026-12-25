package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/** What opens each {@code /warp} name: its Travel Scroll and where that comes from, or a first visit. */
final class WarpScrolls {
    /** Source: SkyHanni BurrowWarpHelper.kt and ForagingTutorialQuest.kt; OBSERVED */
    static final TextPattern REFUSED = TextPattern.anchored("everyday.warp_alias.refused", "fast travel destination",
            "You haven't unlocked this fast travel destination!", "You haven't unlocked this fast travel destination!");
    static final List<TextPattern> ALL = List.of(REFUSED);
    private static final Map<String, Scroll> ROWS = load();

    /**
     * @param itemId empty when the warp opens without a scroll
     * @param market whether the scroll is something players sell; the ones from quests and NPCs are not looked up
     * @param portal the collection tier of a Private Island portal to the same place, or empty
     */
    record Scroll(String itemId, String place, String source, String needs, boolean market, String portal) {
        /** {@code Crypts needs its Travel Scroll: 1.2M · recipe at Zombie Slayer 4 · MVP+}. */
        String line(Prices prices) {
            // An Ironman profile cannot buy it, so what others ask for it says nothing there.
            return line(market && prices.valuation() == Valuation.MARKET ? prices.lowestBin(itemId) : OptionalDouble.empty());
        }

        String line(OptionalDouble price) {
            if (itemId.isEmpty()) return place + " needs no scroll: " + source;
            var parts = new ArrayList<String>();
            if (market && price.orElse(0) > 0) parts.add(Format.shortNumber(Math.round(price.getAsDouble())));
            parts.add(source);
            if (!needs.isEmpty()) parts.add(needs);
            if (!portal.isEmpty()) parts.add("Private Island portal at " + portal);
            return place + " needs its Travel Scroll: " + String.join(" \u00b7 ", parts);
        }
    }

    private WarpScrolls() {}

    /** The scroll of a sent command: {@code warp crypt}; {@code /travel} does the same as {@code /warp}. */
    static Optional<Scroll> of(String command) {
        String[] words = command.strip().toLowerCase(Locale.ROOT).split("\\s+");
        return words.length == 2 && (words[0].equals("warp") || words[0].equals("travel"))
                ? Optional.ofNullable(ROWS.get(words[1])) : Optional.empty();
    }

    static Map<String, Scroll> rows() { return ROWS; }

    private static Map<String, Scroll> load() {
        var rows = new HashMap<String, Scroll>();
        try (var in = WarpScrolls.class.getResourceAsStream("/data/everyday/warp_scrolls.csv")) {
            if (in == null) return Map.of();
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(row -> !row.startsWith("#")).skip(1).toList()) {
                String[] fields = line.split("[|]", -1);
                if (fields.length != 7) continue;
                var scroll = new Scroll(fields[1], fields[2], fields[3], fields[4], fields[5].equals("yes"), fields[6]);
                for (String name : fields[0].split(" ")) rows.put(name, scroll);
            }
        } catch (IOException e) {
            return Map.of();
        }
        return Map.copyOf(rows);
    }
}
