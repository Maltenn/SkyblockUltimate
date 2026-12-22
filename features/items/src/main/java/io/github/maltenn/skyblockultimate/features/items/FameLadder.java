package io.github.maltenn.skyblockultimate.features.items;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

final class FameLadder {
    record Rank(String name, long fame, double multiplier, long votes) {}

    private static final class Table {
        static final List<Rank> ROWS = load();
        static final Map<String, Rank> INDEX = ROWS.stream().collect(Collectors.toMap(r -> key(r.name()), r -> r));

        private static List<Rank> load() {
            var resource = FameLadder.class.getResourceAsStream("/data/items/fame_ranks.tsv");
            try (var reader = new BufferedReader(new InputStreamReader(resource, StandardCharsets.UTF_8))) {
                return reader.lines().filter(s -> !s.startsWith("#")).skip(1).map(s -> {
                    var fields = s.split("\t");
                    return new Rank(fields[0], Long.parseLong(fields[1]), Double.parseDouble(fields[2]),
                            Long.parseLong(fields[3]));
                }).toList();
            } catch (java.io.IOException e) {
                throw new ExceptionInInitializerError(e);
            }
        }
    }

    private static String key(String name) {
        var result = new StringBuilder();
        Normalizer.normalize(name.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).codePoints()
                .filter(c -> Character.getType(c) != Character.NON_SPACING_MARK).forEach(result::appendCodePoint);
        return result.toString();
    }

    static Rank find(String name) {
        return name.isEmpty() ? null : Table.INDEX.get(key(name));
    }

    static List<Rank> after(String name, int count) {
        Rank rank = find(name);
        if (rank == null) return List.of();
        int from = Table.ROWS.indexOf(rank) + 1;
        return Table.ROWS.subList(from, from + Math.clamp(count, 0, Table.ROWS.size() - from));
    }

    static Rank next(String name) {
        var ranks = after(name, 1);
        return ranks.isEmpty() ? null : ranks.getFirst();
    }

    static double museumFactor(double game, Rank rank) {
        return measuredFactor(game, rank).orElse(1);
    }

    static java.util.OptionalDouble measuredFactor(double game, Rank rank) {
        if (rank == null) return java.util.OptionalDouble.empty();
        double factor = Math.round(game / rank.multiplier() * 1000) / 1000.0;
        return factor >= 1 && factor <= 2 ? java.util.OptionalDouble.of(factor) : java.util.OptionalDouble.empty();
    }

    static long perCookie(double multiplier) {
        return Math.round(4800 * multiplier);
    }
}
