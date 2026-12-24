package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.util.ArrayList;
import java.util.List;

/**
 * Counts come from the summary even if Hypixel omits some or all detail.
 *
 * @param seconds how far back the summary reaches, 0 if unknown
 */
record SackMessage(long added, long removed, List<Row> rows, long moreAdded, long moreRemoved,
                   double addedValue, double removedValue, double netValue, long unpriced, long seconds) {
    /** A summary that came in the seconds after a warp when the profile was not known yet. */
    record Early(TextMatch summary, List<String> hover, long millis) {}

    record Row(String name, String id, long delta, String sacks, double eachValue) {
        boolean priced() {
            return Double.isFinite(eachValue);
        }

        double value() {
            return priced() ? delta * eachValue : 0;
        }
    }

    static boolean readable(List<String> hover) {
        return hover.stream().flatMap(String::lines).anyMatch(line -> SackPatterns.ROW.compiled().matcher(line).matches());
    }

    static SackMessage parse(TextMatch summary, List<String> hover, Prices prices, String priceMode) {
        long added = summary.group("added") == null ? 0 : summary.number("added");
        long removed = summary.group("removed") == null ? 0 : summary.number("removed");
        // A remote correction of the pattern may lack the group.
        long seconds = summary.result().namedGroups().containsKey("seconds") ? summary.number("seconds") : 0;
        List<Row> rows = new ArrayList<>();
        long moreAdded = 0;
        long moreRemoved = 0;
        long unpriced = 0;
        double in = 0;
        double out = 0;
        boolean removing = added == 0;
        for (String part : hover) {
            for (String line : part.split("\n")) {
                var header = SackPatterns.HEADER.compiled().matcher(line);
                if (header.matches()) {
                    removing = header.group("kind").equals("Removed");
                    continue;
                }
                var more = SackPatterns.MORE.compiled().matcher(line);
                if (more.matches()) {
                    long count = Long.parseLong(more.group("count").replace(",", ""));
                    if (removing) moreRemoved += count;
                    else moreAdded += count;
                    continue;
                }
                var match = SackPatterns.ROW.compiled().matcher(line);
                if (!match.matches()) continue;
                long delta = Long.parseLong(match.group("delta").replace(",", ""));
                removing = delta < 0;
                String name = match.group("item").strip();
                String id = prices.idForName(name).orElse("");
                double each = id.isEmpty() ? Double.NaN
                        : (priceMode.equals("npc") ? prices.npcSell(id) : prices.worthOf(id)).orElse(Double.NaN);
                Row row = new Row(name, id, delta, match.group("sacks"), each);
                rows.add(row);
                if (!row.priced()) unpriced++;
                if (removing) out -= row.value();
                else in += row.value();
            }
        }
        return new SackMessage(added, removed, List.copyOf(rows), moreAdded, moreRemoved, in, out, in - out, unpriced, seconds);
    }
}
