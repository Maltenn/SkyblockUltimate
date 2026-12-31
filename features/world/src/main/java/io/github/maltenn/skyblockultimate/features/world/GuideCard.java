package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;
import java.util.List;

/**
 * The step to do now, of a guide or of a quest.
 *
 * @param number from 1
 * @param total 0 when nobody knows how many there are
 * @param place where to go, or empty; for another island with the warp to it, after {@link #WARP}
 * @param metres to there on this island, or null when it is on another one
 */
record GuideCard(String guide, int number, int total, String step, List<String> text, String place, Long metres) {
    static final ValueKey<GuideCard> CARD = ValueKey.of("world.guides_card", GuideCard.class);

    /** Letters of a step in one line. Names of tasks are the game's, and some are long. */
    private static final int LINE = 30;
    /** Letters that leave room for the distance. */
    private static final int BESIDE = 24;
    /** Between an island and the warp to it. */
    static final String WARP = " · /warp ";

    static HudWidget widget(Runnable open) {
        return widget("world.guides", "Guide", CARD, new GuideCard("First days", 4, 11, "Talk to the Lazy Miner",
                List.of("He gives you a Stone Pickaxe"), "Lazy Miner", 42L), open);
    }

    /** The same card for something else that has steps. */
    static HudWidget widget(String id, String name, ValueKey<GuideCard> key, GuideCard preview, Runnable open) {
        return HudWidget.builder(id).name(name).show(Show.WHEN_ACTIVE)
                .happening(reader -> reader.get(key).isPresent()).preview(key, preview).onClick(open)
                .content(reader -> reader.get(key).map(GuideCard::render).orElse(Element.EMPTY)).build();
    }

    /** Cut between words, and after the third line. */
    static List<String> wrap(String text) {
        List<String> lines = new ArrayList<>();
        String rest = text.strip();
        while (rest.length() > LINE && lines.size() < 2) {
            int cut = rest.lastIndexOf(' ', LINE);
            if (cut <= 0) cut = LINE;
            lines.add(rest.substring(0, cut).strip());
            rest = rest.substring(cut).strip();
        }
        lines.add(rest.length() > LINE ? rest.substring(0, LINE - 1).strip() + "…" : rest);
        return lines;
    }

    private Element render() {
        List<Element> rows = new ArrayList<>();
        // Only the first line shows without the details key: it says what to do and where.
        if (metres == null && !place.isEmpty()) {
            int warp = place.indexOf(WARP);
            rows.add(warp < 0 ? Ui.line("Go to " + place) : Ui.row("Go to " + place.substring(0, warp), place.substring(warp + 3)));
        }
        if (metres != null && step.length() <= BESIDE) rows.add(Ui.row(step, metres + " m"));
        else {
            for (String line : wrap(step)) rows.add(Ui.line(line));
            if (metres != null) rows.add(Ui.row(place, metres + " m"));
        }
        for (String line : text) rows.add(Ui.hint(line));
        return Ui.card(total == 0 ? Ui.header(guide) : Ui.header(guide, Ui.value(number + "/" + total)), rows);
    }
}
