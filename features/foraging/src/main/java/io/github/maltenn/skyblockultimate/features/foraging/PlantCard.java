package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.List;

record PlantCard(int total, List<Row> rows, long picked) {
    static final ValueKey<PlantCard> KEY = ValueKey.of("foraging.plant_card", PlantCard.class);
    record Row(String name, String text) {}

    static HudWidget widget() {
        return HudWidget.builder("foraging.plants").hiddenByDefault().name("Plants").show(Show.WHEN_ACTIVE)
                .activity(KEY).happening(r -> r.get(KEY).isPresent())
                .placement(Placement.below(Id.of("foraging.critters"), 4)).content(PlantCard::render)
                .preview(KEY, new PlantCard(4, List.of(new Row("Lushlilac", "3 plants · 12 m ↗"),
                        new Row("Sea Lumies", "1 plant · 20 m ←")), 5)).build();
    }

    static Element render(ValueReader reader) {
        var card = reader.get(KEY).orElse(null);
        if (card == null) return Element.EMPTY;
        var lines = new ArrayList<Element>();
        for (var row : card.rows) {
            lines.add(Ui.row(row.name, row.text, lines.isEmpty() ? Tone.ACCENT : Tone.NEUTRAL));
        }
        if (card.picked > 0) lines.add(Ui.row("Picked", Long.toString(card.picked)));
        return Ui.card(Ui.header("Plants", Ui.value(card.total + " near")), lines);
    }
}
