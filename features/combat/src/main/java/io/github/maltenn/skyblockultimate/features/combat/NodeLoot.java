package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.Function;

final class NodeLoot {
    static final int LIMIT = 64;
    private static final String OTHER = "drop_other";
    private final Map<String, String> ids = new LinkedHashMap<>();

    record Drop(String name, long amount, boolean nest) {
        OptionalDouble value(Function<String, OptionalDouble> price) {
            if (nest || name.equalsIgnoreCase("Enderman Pet")) return OptionalDouble.empty();
            var unit = price.apply(name.startsWith("◆ ") ? name.substring(2) : name);
            if (unit.isEmpty() || unit.getAsDouble() <= 0) return OptionalDouble.empty();
            double coins = unit.getAsDouble() * amount;
            return Double.isFinite(coins) ? OptionalDouble.of(coins) : OptionalDouble.empty();
        }
    }

    static Drop read(TextMatch match) {
        String item = match.group("item").strip();
        long amount = match.group("amount") == null ? 1 : match.number("amount");
        if (item.equalsIgnoreCase("Enderman")) item = "Enderman Pet";
        return new Drop(item, amount, item.equalsIgnoreCase("Endermite Nest"));
    }

    int size() { return ids.size(); }

    // Replaying the profile's ordered name labels restores the same collision suffixes.
    String counter(String name) {
        if (ids.containsKey(name)) return ids.get(name);
        if (ids.size() == LIMIT) return OTHER;
        StringBuilder slug = new StringBuilder("drop");
        boolean separator = true;
        for (char ch : name.toLowerCase(Locale.ROOT).toCharArray()) {
            if (ch >= 'a' && ch <= 'z' || ch >= '0' && ch <= '9') {
                if (separator) slug.append('_');
                slug.append(ch);
                separator = false;
            } else {
                separator = true;
            }
        }
        if (slug.length() == 4) slug.append("_item");
        String id = slug.toString();
        for (int suffix = 2; OTHER.equals(id) || ids.containsValue(id); suffix++) {
            id = slug + "_" + suffix;
        }
        ids.put(name, id);
        return id;
    }
}
