package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.List;

record BlessingCard(List<Span> first, List<Span> second, String finder) {
    static final BlessingCard PREVIEW = new BlessingCard(List.of(Span.of("Power 29 · Time 5")),
            List.of(Span.of("Life 10 · Stone 5 · Wisdom 5")), "Last: Player1, Power 5");

    Element render() {
        // The first shown line carries the word, so the card needs no header of its own.
        boolean lead = !first.isEmpty();
        return Ui.card(Ui.row("Blessings", (lead ? first : second).toArray(Span[]::new)),
                lead ? line(second) : Element.EMPTY, finder.isEmpty() ? Element.EMPTY : Ui.hint(finder));
    }

    private static Element line(List<Span> spans) {
        return spans.isEmpty() ? Element.EMPTY : Ui.flat(spans.toArray(Span[]::new));
    }
}
