package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;
import java.util.List;

/**
 * The step to do now.
 *
 * @param number from 1
 * @param place where to go, or empty
 * @param metres to there on this island, or null when it is on another one
 */
record GuideCard(String guide, int number, int total, String step, List<String> text, String place, Long metres) {
    static final ValueKey<GuideCard> CARD = ValueKey.of("world.guides_card", GuideCard.class);

    static HudWidget widget(Runnable open) {
        return HudWidget.builder("world.guides").name("Guide").show(Show.WHEN_ACTIVE)
                .happening(reader -> reader.get(CARD).isPresent())
                .preview(CARD, new GuideCard("First days", 4, 11, "Talk to the Lazy Miner",
                        List.of("He gives you a Stone Pickaxe"), "Lazy Miner", 42L))
                .onClick(open)
                .content(reader -> reader.get(CARD).map(GuideCard::render).orElse(Element.EMPTY)).build();
    }

    private Element render() {
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.line(step));
        if (metres != null) rows.add(Ui.row(place, metres + " m", Tone.ACCENT));
        else if (!place.isEmpty()) rows.add(Ui.hint("On: " + place));
        for (String line : text) rows.add(Ui.hint(line));
        return Ui.card(Ui.header(guide, Ui.value(number + "/" + total, Tone.ACCENT)), rows);
    }
}
