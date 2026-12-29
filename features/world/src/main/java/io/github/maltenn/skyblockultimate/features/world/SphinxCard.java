package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.List;

record SphinxCard(String label, String answer, Tone tone) {
    static final ValueKey<SphinxCard> CARD = ValueKey.of("diana.sphinx_card", SphinxCard.class);

    static SphinxCard preview() {
        return new SphinxCard("Rarity", "B) Divine", Tone.SUCCESS);
    }

    static HudWidget widget() {
        return HudWidget.builder("world.diana_sphinx").name("Sphinx")
                .placement(Placement.below(Id.of("world.diana_lobby"), 4)).takesTurns("world.diana_burrows", 50).rows(2)
                .happening(r -> r.get(CARD).isPresent())
                .content(r -> r.get(CARD).map(SphinxCard::render).orElse(Element.EMPTY))
                .preview(CARD, preview()).build();
    }

    private Element render() {
        return Ui.card(Ui.header("Sphinx", Ui.chip(label, label.equals("unknown") ? Tone.WARNING : Tone.ACCENT)),
                List.of(Ui.row("Answer", answer, tone)));
    }
}
