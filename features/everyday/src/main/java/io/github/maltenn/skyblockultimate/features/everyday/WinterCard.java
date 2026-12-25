package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Locale;

record WinterCard(Long seconds, String player, WinterBook.Defense defense) {
    static Element content(ValueReader values) {
        return values.get(Winter.CARD).map(WinterCard::render).orElse(Element.EMPTY);
    }

    Element render() {
        var rows = new ArrayList<Element>();
        if (seconds != null) rows.add(Ui.row("Workshop closes", "in " + SkyblockCalendar.countdown(Duration.ofSeconds(seconds)), Tone.WARNING));
        if (player != null) rows.add(Ui.row("Reindrake", "from " + player, Tone.INFO));
        if (defense != null && defense.participating()) {
            add(rows, "Wave", defense.wave());
            Long next = defense.next();
            if (next != null) rows.add(Ui.row("Next wave", next == 0 ? "Soon"
                    : "in " + SkyblockCalendar.countdown(Duration.ofSeconds(next)), Tone.INFO));
            add(rows, "Damage", defense.damage());
            add(rows, "Cube damage", defense.cube());
            add(rows, "Magma Cubes", defense.magma());
        }
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Element.EMPTY, rows);
    }

    private static void add(ArrayList<Element> rows, String label, Long value) {
        if (value != null && value > 0) rows.add(Ui.row(label, String.format(Locale.US, "%,d", value), Tone.NEUTRAL));
    }
}
