package io.github.maltenn.skyblockultimate.features.items;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

enum SuperpairsTier {
    BEGINNER(2, 7), HIGH(4, 5), GRAND(4, 5), SUPREME(4, 7), TRANSCENDENT(4, 7), METAPHYSICAL(4, 7), UNKNOWN(0, 0);

    private final Set<Integer> grid;

    SuperpairsTier(int rows, int columns) {
        var slots = new LinkedHashSet<Integer>();
        int first = (6 - rows) / 2 * 9 + (9 - columns) / 2;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < columns; col++) slots.add(first + row * 9 + col);
        }
        grid = Set.copyOf(slots);
    }

    static SuperpairsTier of(String name) {
        for (var tier : values()) if (tier.name().equalsIgnoreCase(name)) return tier;
        return UNKNOWN;
    }

    Set<Integer> grid() { return grid; }
    String id() { return name().toLowerCase(Locale.ROOT); }
    String label() { return name().charAt(0) + id().substring(1); }
}
