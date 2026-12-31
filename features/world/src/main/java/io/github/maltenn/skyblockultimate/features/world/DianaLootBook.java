package io.github.maltenn.skyblockultimate.features.world;

import java.util.*;
import java.util.function.Function;

/** One scope. Store quantities so a price refresh can revalue the same haul. */
final class DianaLootBook {
    record Row(String id, long count, boolean shared, long value) {}
    record Summary(long profit, long rate, long each, long unknown, List<Row> rows) {}

    long burrows, coins, crown, millis;
    private final Map<String, Long> items = new TreeMap<>();

    void coins(long amount, boolean diverted) {
        if (diverted) crown += amount;
        else coins += amount;
    }

    void add(String id, long count, boolean shared) {
        items.merge((shared ? "+" : "") + id, count, Long::sum);
    }

    void remove(String id, long count, boolean shared) {
        items.computeIfPresent((shared ? "+" : "") + id, (key, had) -> had > count ? had - count : null);
    }

    void compact(long batches) {
        for (boolean shared : List.of(false, true)) {
            String key = (shared ? "+" : "") + DianaDrops.CLAW;
            long available = items.getOrDefault(key, 0L);
            long convert = Math.min(batches, available / 160);
            if (convert == 0) continue;
            if (available == 160 * convert) items.remove(key);
            else items.put(key, available - 160 * convert);
            add(DianaDrops.ENCHANTED, convert, shared);
            batches -= convert;
        }
    }

    /** Before ten minutes one Chimera would be shown as six or more an hour. */
    static final long ENOUGH = 600_000;

    Summary summary(Function<String, OptionalDouble> prices, boolean includeCrown) {
        double profit = coins + (includeCrown ? crown : 0);
        long unknown = 0;
        var rows = new ArrayList<Row>();
        for (var entry : items.entrySet()) {
            boolean shared = entry.getKey().startsWith("+");
            String id = entry.getKey().substring(shared ? 1 : 0);
            long count = entry.getValue();
            var price = prices.apply(id);
            double value = price.orElse(0) * count;
            if (price.isEmpty()) unknown += count;
            else profit += value;
            rows.add(new Row(id, count, shared, price.isEmpty() ? -1 : Math.round(value)));
        }
        rows.sort(Comparator.comparingLong(Row::value).reversed());
        return new Summary(Math.round(profit), millis < ENOUGH ? 0 : Math.round(profit * 3600000 / millis),
                burrows == 0 ? 0 : Math.round(profit / burrows), unknown, List.copyOf(rows));
    }

    String encode() {
        var data = new StringJoiner(",");
        data.add("v1").add("" + burrows).add("" + coins).add("" + crown).add("" + millis);
        items.forEach((id, count) -> data.add(id).add(count.toString()));
        return data.toString();
    }

    static DianaLootBook decode(String label) {
        var book = new DianaLootBook();
        var fields = label.split(",");
        if (fields.length < 5 || fields.length % 2 == 0 || !fields[0].equals("v1")) return book;
        try {
            book.burrows = amount(fields[1]);
            book.coins = amount(fields[2]);
            book.crown = amount(fields[3]);
            book.millis = amount(fields[4]);
            for (int i = 5; i < fields.length; i += 2) book.items.put(fields[i], amount(fields[i + 1]));
            return book;
        } catch (NumberFormatException invalid) {
            return new DianaLootBook();
        }
    }

    private static long amount(String field) {
        return Math.max(0, Long.parseLong(field));
    }
}
