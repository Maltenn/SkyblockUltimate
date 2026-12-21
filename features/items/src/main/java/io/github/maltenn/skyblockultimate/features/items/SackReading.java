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
                    || ItemPatterns.NAVIGATION.compiled().matcher(item.name()).matches()) continue;
            readItem(item, idForName, lines);
        }
        // Opening snapshots and unrecognised layouts must never empty a saved sack.
        return lines.isEmpty() ? Optional.empty()
                : Optional.of(new Reading(sack, slug(sack), List.copyOf(lines), page, pages));
    }

    private static void readItem(MenuItem item, Function<String, Optional<String>> lookup, List<Line> lines) {
        Stored stored = stored(item.lore()).orElse(null);
        OptionalLong capacity = stored == null ? OptionalLong.empty() : OptionalLong.of(stored.limit());
        boolean approx = stored != null && stored.approx();
        var gem = SackContentPatterns.GEM_NAME.compiled().matcher(item.name());
        if (gem.matches()) {
            int before = lines.size();
            for (String text : item.lore()) {
                var row = SackContentPatterns.GEM_ROW.compiled().matcher(text.strip());
                if (!row.matches()) continue;
                String quality = row.group("quality") == null ? gem.group("grade") : row.group("quality");
                if (quality == null) continue;
                String base = quality + " " + gem.group("gem");
                String id = base.toUpperCase(Locale.ROOT).replace(' ', '_') + "_GEM";
                String have = row.group("have");
                boolean rounded = Character.isLetter(have.charAt(have.length() - 1));
                lines.add(new Line(id, base + " Gemstone", Optional.of(id), scaled(have).longValue(), capacity, approx || rounded));
            }
            if (before != lines.size()) return;
        }
        if (stored == null) return;
        var id = item.skyblockId().filter(s -> !s.isBlank()).or(() -> lookup.apply(item.name()));
        lines.add(new Line(key(item.name(), id), item.name(), id, stored.amount(), capacity, approx));
    }

    record Stored(long amount, long limit, boolean approx) {}

    static Optional<Stored> stored(List<String> lore) {
        for (String text : lore) {
            var match = SackContentPatterns.STORED.compiled().matcher(text.strip());
            if (!match.matches()) continue;
            String count = match.group("have");
            String limit = match.group("cap");
            BigDecimal held = scaled(count);
            BigDecimal value = scaled(limit);
            BigDecimal max = BigDecimal.valueOf(Long.MAX_VALUE);
            if (held.compareTo(max) > 0 || value.compareTo(max) > 0) continue;
            long cap = value.setScale(0, RoundingMode.HALF_UP).longValue();
            if (cap == 0) continue;
            long exact = Character.isLetter(limit.charAt(limit.length() - 1)) ? snap(cap) : cap;
            // A rounded full stack represents the snapped capacity. Never round an explicit count.
            boolean full = Character.isLetter(count.charAt(count.length() - 1)) && held.compareTo(value) == 0;
            long capacity = exact == 0 ? cap : exact;
            return Optional.of(new Stored(full ? capacity : held.longValue(), capacity, exact == 0));
        }
        return Optional.empty();
    }

    private static BigDecimal scaled(String text) {
        int power = switch (Character.toLowerCase(text.charAt(text.length() - 1))) {
            case 'k' -> 3;
            case 'm' -> 6;
            case 'b' -> 9;
            default -> 0;
        };
        String digits = power == 0 ? text : text.substring(0, text.length() - 1);
        return new BigDecimal(digits.replace(",", "")).movePointRight(power);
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
