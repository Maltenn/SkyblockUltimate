package io.github.maltenn.skyblockultimate.features.combat;

import java.util.Locale;

enum DragonKind {
    PROTECTOR, OLD, WISE, UNSTABLE, YOUNG, STRONG, SUPERIOR, UNKNOWN;

    static DragonKind of(String text) {
        if (text == null) return UNKNOWN;
        String name = text.strip().toUpperCase(Locale.ROOT);
        if (name.startsWith("(") && name.endsWith(")")) name = name.substring(1, name.length() - 1).strip();
        if (name.endsWith(" DRAGON")) name = name.substring(0, name.length() - 7);
        for (DragonKind kind : values()) if (kind.name().equals(name)) return kind;
        return UNKNOWN;
    }

    String label() {
        return name().charAt(0) + id().substring(1);
    }

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
