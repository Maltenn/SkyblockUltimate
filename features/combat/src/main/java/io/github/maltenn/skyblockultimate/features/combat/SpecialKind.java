package io.github.maltenn.skyblockultimate.features.combat;

import java.util.Locale;

enum SpecialKind {
    RUNIC, CORRUPTED, BOTH;

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    boolean runic() {
        return this != CORRUPTED;
    }

    boolean corrupted() {
        return this != RUNIC;
    }

    String label() {
        return switch (this) {
            case RUNIC -> "Runic";
            case CORRUPTED -> "Corrupted";
            case BOTH -> "Runic · Corrupted";
        };
    }
}
