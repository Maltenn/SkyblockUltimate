package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

record SackRows(List<Row> rows, boolean incomplete) {
    record Row(String name, long delta) {}

    static SackRows parse(ChatReceived chat, Function<TextPattern, Pattern> compiled) {
        if (!compiled.apply(SackPatterns.SUMMARY).matcher(chat.text()).matches()) {
            return new SackRows(List.of(), false);
        }
        List<Row> rows = new ArrayList<>();
        boolean incomplete = false;
        for (String part : chat.hover()) {
            for (String line : part.split("\n")) {
                var match = compiled.apply(SackPatterns.ROW).matcher(line);
                if (match.matches()) {
                    rows.add(new Row(match.group("item"), Long.parseLong(match.group("delta").replace(",", ""))));
                } else if (compiled.apply(SackPatterns.MORE).matcher(line).matches()
                        || !line.isBlank() && !compiled.apply(SackPatterns.HEADER).matcher(line).matches()) {
                    incomplete = true;
                }
            }
        }
        return new SackRows(List.copyOf(rows), incomplete || rows.isEmpty());
    }

    /**
     * The price key of a row. Gemstones carry their stat icon in front (Skyblocker PowderMiningTracker.java,
     * SkyHanni SackApi.kt), and the item list may show another icon or none.
     */
    static Optional<String> id(String name, Prices prices) {
        var known = prices.idForName(name);
        if (known.isPresent()) return known;
        int start = 0;
        while (start < name.length() && !Character.isLetterOrDigit(name.codePointAt(start))) {
            start += Character.charCount(name.codePointAt(start));
        }
        String plain = name.substring(start);
        known = start == 0 ? known : prices.idForName(plain);
        if (known.isPresent() || !plain.endsWith(" Gemstone")) return known;
        return Optional.of(plain.substring(0, plain.length() - "stone".length())
                .toUpperCase(Locale.ROOT).replace(' ', '_'));
    }

    /**
     * The rows with each item netted to one change (#506): a sack that compacts while it fills
     * reports {@code +2,079 Oak Log} and {@code -2,080 Oak Log} in the same message. Items whose
     * changes cancel out are dropped; order follows each item's first row.
     */
    List<Row> netted() {
        var net = new LinkedHashMap<String, Long>();
        for (Row row : rows) {
            net.merge(row.name(), row.delta(), Long::sum);
        }
        List<Row> out = new ArrayList<>();
        net.forEach((name, delta) -> {
            if (delta != 0) out.add(new Row(name, delta));
        });
        return List.copyOf(out);
    }

    /**
     * True when {@code row} is what is left of a compaction: a net removal of an item whose
     * enchanted form ({@code Enchanted <name>}) was added in the same message. Its value still
     * counts, but it is not a pickup row of its own.
     */
    static boolean compacted(Row row, List<Row> netted) {
        if (row.delta() >= 0) return false;
        String product = "Enchanted " + row.name();
        for (Row other : netted) {
            if (other.delta() > 0 && other.name().equalsIgnoreCase(product)) return true;
        }
        return false;
    }
}
