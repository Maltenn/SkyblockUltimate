package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.Locale;

enum PracticeKind {
    ORDER("Order"), PANES("Panes"), STARTS_WITH("Starts With"),
    COLOR("Color"), SAME_COLOR("Same color"), MELODY("Melody");

    private final String label;

    PracticeKind(String label) { this.label = label; }

    String id() { return name().toLowerCase(Locale.ROOT); }
    String label() { return label; }
}
