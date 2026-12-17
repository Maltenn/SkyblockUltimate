package io.github.maltenn.skyblockultimate.features.garden;

import java.util.List;
import java.util.Locale;

final class PlotCostTable {
    static final int BUNDLE = 160;

    enum Group {
        A(1, 1, 2, 4, 8),
        B(3, 16, 24, 32, 48),
        C(5, 64, 96, 128, BUNDLE, BUNDLE, 2 * BUNDLE, 2 * BUNDLE, 3 * BUNDLE,
                3 * BUNDLE, 4 * BUNDLE, 5 * BUNDLE, 7 * BUNDLE),
        D(7, 8 * BUNDLE, 10 * BUNDLE, 12 * BUNDLE, 15 * BUNDLE);

        final int level;
        final List<Integer> costs;

        Group(int level, Integer... costs) {
            this.level = level;
            this.costs = List.of(costs);
        }

        String id() { return name().toLowerCase(Locale.ROOT); }
    }

    private PlotCostTable() {}

    static Group group(String plotNumber) {
        int n = Integer.parseInt(plotNumber);
        if (n < 1 || n > 24) throw new IllegalArgumentException(plotNumber);
        return n <= 4 ? Group.A : n <= 8 ? Group.B : n <= 20 ? Group.C : Group.D;
    }

    static List<Integer> costs(Group group) { return group.costs; }

    static int nextCost(Group group, int owned) {
        return owned >= costs(group).size() ? 0 : costs(group).get(owned);
    }

    static int remaining(Group group, int owned) {
        return costs(group).stream().skip(owned).mapToInt(Integer::intValue).sum();
    }

    static int total() {
        int sum = 0;
        for (Group group : Group.values()) sum += remaining(group, 0);
        return sum;
    }
}
