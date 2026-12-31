package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.Tier;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/** What the slayer bosses drop since patch 0.27.3: every drop rolls for itself, with a flat chance. Dyes are left out. */
final class SlayerDrops {
    /**
     * @param item its price key
     * @param level the slayer level it asks for
     * @param amounts the average amount in Tiers I to V, 0 where it does not drop
     * @param chances from 0 to 1, in Tiers I to V
     */
    record Drop(SlayerLevels line, String item, int level, List<Double> amounts, List<Double> chances) {
        double amount(int tier) {
            return amounts.get(tier - 1);
        }

        double chance(int tier) {
            return chances.get(tier - 1);
        }

        /** The lowest tier that drops it. */
        int from() {
            int tier = 1;
            while (amount(tier) == 0) tier++;
            return tier;
        }
    }

    private static final class Table {
        static final List<Drop> ROWS = load();

        private static List<Drop> load() {
            var rows = new ArrayList<Drop>();
            var stream = Objects.requireNonNull(SlayerDrops.class.getResourceAsStream("/data/combat/slayer_drops.csv"));
            try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                for (String line; (line = reader.readLine()) != null;) {
                    if (line.startsWith("#")) continue;
                    String[] cells = line.split(",", -1);
                    rows.add(new Drop(SlayerLevels.valueOf(cells[0].toUpperCase(Locale.ROOT)), cells[1],
                            Integer.parseInt(cells[2]), tiers(cells[3], 1), tiers(cells[4], 100)));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return List.copyOf(rows);
        }

        private static List<Double> tiers(String cell, double divisor) {
            String[] parts = cell.split("/");
            var all = new ArrayList<Double>(5);
            for (int i = 0; i < 5; i++) all.add(Double.parseDouble(parts[parts.length == 1 ? 0 : i]) / divisor);
            return List.copyOf(all);
        }
    }

    private SlayerDrops() {}

    static List<Drop> all() {
        return Table.ROWS;
    }

    static Optional<Drop> find(SlayerLevels line, String item) {
        for (Drop drop : Table.ROWS) {
            if (drop.line() == line && drop.item().equals(item)) return Optional.of(drop);
        }
        return Optional.empty();
    }

    /** What a boss of this tier can drop for a player of this slayer level. */
    static List<Drop> from(Tier tier, int level) {
        return Table.ROWS.stream()
                .filter(drop -> drop.line() == tier.line() && drop.level() <= level && drop.amount(tier.number()) > 0).toList();
    }
}
