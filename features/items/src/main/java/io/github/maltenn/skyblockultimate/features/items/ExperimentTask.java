package io.github.maltenn.skyblockultimate.features.items;

import java.util.Locale;

enum ExperimentTask {
    SUPERPAIRS, CHRONOMATRON, ULTRASEQUENCER;

    static ExperimentTask of(String name) { return valueOf(name.toUpperCase(Locale.ROOT)); }
    String id() { return name().toLowerCase(Locale.ROOT); }
    String label() { return name().charAt(0) + id().substring(1); }
}
