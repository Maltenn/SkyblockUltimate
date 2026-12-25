package io.github.maltenn.skyblockultimate.features.garden;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The Greenhouse mutations by SkyBlock id, with what has to stand around the empty slot. */
record MutationTable(Map<String, Mutation> byId) {
    private static final List<String> RARITIES = List.of("common", "uncommon", "rare", "epic", "legendary");
    static final MutationTable BUNDLED = load();
    private static final Map<String, Mutation> BY_NAME = BUNDLED.byId().values().stream()
            .collect(Collectors.toMap(m -> plain(m.name()), m -> m));

    /**
     * @param slots how many of the slots around it this plant has to fill
     * @param width of the plant itself, 1 to 3 slots
     */
    record Need(int slots, String id, String name, int width) {
        /** Fewest plants that fill the slots. A 3x3 plant touches at most three in a row. */
        int plants() {
            return Math.ceilDiv(slots, width);
        }

        @Override
        public String toString() {
            return slots + " " + name + (width > 1 ? " slots" : "");
        }
    }

    /**
     * @param chance percent a growth cycle, 0 when it does not come by itself
     * @param way how to get it when no plants are named, else empty
     */
    record Mutation(String id, String name, int rank, int size, String ground, int stages, double chance,
                    List<Need> needs, String way) {
        String chanceText() {
            return chance == (long) chance ? (long) chance + "%" : chance + "%";
        }
    }

    private static MutationTable load() {
        var found = new LinkedHashMap<String, Mutation>();
        try (var in = MutationTable.class.getResourceAsStream("/data/garden/mutations.csv")) {
            for (String row : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                if (row.startsWith("#") || row.startsWith("id,")) continue;
                String[] cell = row.split(",", -1);
                var needs = new ArrayList<Need>();
                for (String need : cell[7].isEmpty() ? new String[0] : cell[7].split(";")) {
                    String[] part = need.split("\\*");
                    needs.add(new Need(Integer.parseInt(part[0]), part[1], part[2], Integer.parseInt(part[3])));
                }
                found.put(cell[0], new Mutation(cell[0], cell[1], RARITIES.indexOf(cell[2]), Integer.parseInt(cell[3]),
                        cell[4], Integer.parseInt(cell[5]), Double.parseDouble(cell[6]), List.copyOf(needs), cell[8]));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new MutationTable(found);
    }

    Optional<Mutation> forId(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    /** By its name, however the game writes it: with hyphens, spaces or other capitals. */
    Optional<Mutation> forName(String name) {
        return Optional.ofNullable(BY_NAME.get(plain(name)));
    }

    /** What the player typed: a whole name, else the only one that starts with or contains it. */
    Optional<Mutation> typed(String input) {
        String wanted = plain(input);
        if (wanted.isEmpty()) return Optional.empty();
        for (Predicate<String> fits : List.<Predicate<String>>of(wanted::equals, n -> n.startsWith(wanted),
                n -> n.contains(wanted))) {
            var hits = all(m -> fits.test(plain(m.name()))).toList();
            if (hits.size() == 1) return Optional.of(hits.getFirst());
            if (!hits.isEmpty()) return Optional.empty();
        }
        return Optional.empty();
    }

    private static String plain(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
    }

    /** Other mutations that need this one. */
    List<Mutation> usedFor(String id) {
        return all(m -> m.needs().stream().anyMatch(n -> n.id().equals(id))).toList();
    }

    private Stream<Mutation> all(Predicate<Mutation> which) {
        return byId.values().stream().filter(which);
    }
}
