package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Function;

final class SackReading {
    private SackReading() {}

    record Reading(String sack, String slug, List<Line> lines, int page, int pages) {
        Reading(String sack, String slug, List<Line> lines) {
            this(sack, slug, lines, 1, 1);
        }
    }

    record Line(String key, String name, Optional<String> id, long amount, OptionalLong capacity, boolean approx) {}

    static String slug(String name) {
        return name.strip().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
    }

    static String unsized(String name) {
        for (String size : List.of("Small ", "Medium ", "Large ")) {
            if (name.startsWith(size)) return name.substring(size.length());
        }
        return name;
    }

    static String key(String name, Optional<String> id) {
        return id.orElseGet(() -> "name:" + name.toLowerCase(Locale.ROOT));
    }

    static Optional<Reading> read(Menu menu, Function<String, Optional<String>> idForName) {
        var title = SackContentPatterns.SACK.compiled().matcher(menu.title());
        if (!title.matches()) return Optional.empty();
        int page = title.group("page") == null ? 1 : Integer.parseInt(title.group("page"));
        int pages = title.group("pages") == null ? 1 : Integer.parseInt(title.group("pages"));
        if (page > pages) return Optional.empty();
        String sack = title.group("sack");
        List<Line> lines = new ArrayList<>();
        for (MenuItem item : menu.items()) {
            if (item.slot() >= menu.slots() || item.itemId().endsWith("_pane") || item.name().isBlank()
                    || List.of("Go Back", "Close", "Next Page", "Previous Page").contains(item.name())) continue;
            readItem(item, idForName, lines);
        }
        // Opening snapshots and unrecognised layouts must never empty a saved sack.
        return lines.isEmpty() ? Optional.empty()
                : Optional.of(new Reading(sack, slug(sack), List.copyOf(lines), page, pages));
    }

    private static void readItem(MenuItem item, Function<String, Optional<String>> lookup, List<Line> lines) {
        OptionalLong capacity = OptionalLong.empty();
        boolean approx = false;
        long amount = 0;
        for (String text : item.lore()) {
            var stored = SackContentPatterns.STORED.compiled().matcher(text.strip());
            if (!stored.matches()) continue;
            amount = number(stored.group("have"));
            String unit = stored.group("unit");
            BigDecimal value = new BigDecimal(stored.group("cap").replace(",", ""));
            if (unit != null) value = value.movePointRight(unit.equals("k") ? 3 : 6);
            if (value.signum() == 0 || value.compareTo(BigDecimal.valueOf(Long.MAX_VALUE)) > 0) break;
            long cap = value.setScale(0, RoundingMode.HALF_UP).longValue();
            if (cap == 0) break;
            long exact = unit == null ? cap : snap(cap);
            approx = exact == 0;
            capacity = OptionalLong.of(approx ? cap : exact);
            break;
        }
        var gem = SackContentPatterns.GEM_NAME.compiled().matcher(item.name());
        if (gem.matches()) {
            int before = lines.size();
            for (String text : item.lore()) {
                var row = SackContentPatterns.GEM_ROW.compiled().matcher(text.strip());
                if (!row.matches()) continue;
                String base = row.group("quality") + " " + gem.group("gem");
                String id = base.toUpperCase(Locale.ROOT).replace(' ', '_') + "_GEM";
                lines.add(new Line(id, base + " Gemstone", Optional.of(id), number(row.group("have")), capacity, approx));
            }
            if (before != lines.size()) return;
        }
        if (capacity.isEmpty()) return;
        var id = item.skyblockId().filter(s -> !s.isBlank()).or(() -> lookup.apply(item.name()));
        lines.add(new Line(key(item.name(), id), item.name(), id, amount, capacity, approx));
    }

    private static long number(String text) {
        return Long.parseLong(text.replace(",", ""));
    }

    private static long snap(long cap) {
        for (long tier : List.of(2240L, 6720L, 20160L, 128000L, 512000L, 2560000L)) {
            for (int n = 1; n <= 3; n++) {
                long candidate = tier * n;
                if (Math.abs(cap - candidate) <= candidate / 100.0) return candidate;
            }
        }
        return 0;
    }
}
