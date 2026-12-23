package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Locale;
import java.util.Optional;

enum TermKind {
    ORDER("Order", OrderPatterns.TITLE),
    PANES("Panes", PanesPatterns.TITLE),
    STARTS_WITH("Letter", null),
    COLOR("Color", ColorPatterns.SELECT),
    SAME_COLOR("Same color", ColorPatterns.SAME),
    MELODY("Melody", TermPatterns.MELODY);

    private final String label;
    private final TitleMatch title;

    TermKind(String label, TextPattern title) {
        this.label = label;
        this.title = title == null ? null : new TitleMatch(title);
    }

    String id() { return name().toLowerCase(Locale.ROOT); }
    String label() { return label; }

    static Optional<TermKind> of(Menu menu) {
        if (TerminalMenu.kind(menu).isPresent()) return Optional.of(STARTS_WITH);
        for (var kind : values()) {
            if (kind.title != null && kind.title.test(menu.title())) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }
}
