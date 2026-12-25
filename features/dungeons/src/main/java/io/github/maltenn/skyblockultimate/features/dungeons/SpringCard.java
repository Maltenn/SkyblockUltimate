package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.Locale;

record SpringCard(int steps, Double blocks, boolean estimated, float progress, boolean crystals) {
    static final ValueKey<SpringCard> KEY = ValueKey.of("dungeon.spring_card", SpringCard.class);

    static Element content(ValueReader values) {
        var card = values.get(KEY).orElse(null);
        if (card == null) return Element.EMPTY;
        Tone tone = card.progress >= 1 ? Tone.SUCCESS : Tone.NEUTRAL;
        var rows = new ArrayList<Element>();
        if (card.blocks != null) rows.add(Ui.row("Height", String.format(Locale.ROOT, card.estimated ? "~%.1f m" : "%.1f m", card.blocks)));
        rows.add(Ui.meter(card.progress, card.progress >= 1 ? Tone.SUCCESS : Tone.ACCENT));
        if (card.crystals) rows.add(Ui.hint("For the crystals"));
        return Ui.card(Ui.header("Spring Boots", Ui.value("Charge " + card.steps, tone)), rows);
    }
}
