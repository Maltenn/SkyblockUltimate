package io.github.maltenn.skyblockultimate.features.garden;

import java.util.List;
import java.util.Map;

/** A single read. Missing stats stay absent, including on partial menu updates. */
record FortuneSnapshot(Source source, long time, Map<String, Double> stats, Gear armor, Gear equipment,
                       Double chance) {
    FortuneSnapshot {
        stats = Map.copyOf(stats);
    }

    enum Source { TAB, MENU }

    record Gear(Map<String, Double> stats) {
        static final Gear EMPTY = new Gear(Map.of());
        Gear {
            stats = Map.copyOf(stats);
        }

        double amount(String crop) {
            return stats.getOrDefault("Farming", 0d) + stats.getOrDefault(crop, 0d);
        }
    }

    record Upgrade(int tier, int max, double fortune) {}
    record Anita(double current, double gain, String medals, long tickets) {
        int tier() { return (int) Math.round(current / gain); }
    }
    record Total(double value, Source source, long age) {
        double effective(int penalty) {
            return source == Source.MENU ? value * (100 - penalty) / 100 : value;
        }
    }
    record Row(String label, double amount) {
        boolean warning() { return label.equals("Other") && amount < 0; }
    }
    record Breakdown(List<Row> rows, double other) {}
}
