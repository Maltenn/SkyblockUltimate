package io.github.maltenn.skyblockultimate.features.world.relic;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;
import java.util.List;

/** @param nearest metres to the nearest missing relic, or null */
record RelicCard(int found, int total, int unknown, Long nearest) {
    static final ValueKey<RelicCard> CARD = ValueKey.of("world.relics_card", RelicCard.class);

    static HudWidget widget() {
        return HudWidget.builder("world.relics").name("Relics").show(Show.WHEN_ACTIVE)
                .happening(reader -> reader.get(CARD).isPresent())
                .preview(CARD, new RelicCard(12, 28, 0, 24L))
                .content(reader -> reader.get(CARD).map(RelicCard::render).orElse(Element.EMPTY)).build();
    }

    private Element render() {
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Found", found + "/" + total, Tone.ACCENT));
        rows.add(Ui.meter((float) found / total, Tone.ACCENT));
        if (nearest != null) rows.add(Ui.row("Next", nearest + " m", Tone.ACCENT));
        if (unknown > 0) rows.add(Ui.hint(unknown + " found, place unknown: click them again"));
        return Ui.card("Relics", rows.toArray(Element[]::new));
    }
}
