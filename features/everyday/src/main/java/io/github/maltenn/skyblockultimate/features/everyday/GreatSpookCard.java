package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.time.Duration;
import java.util.ArrayList;
import java.util.OptionalLong;

record GreatSpookCard(boolean visible, long left, OptionalLong fear, long fears, long math) {
    static Element preview() {
        return new GreatSpookCard(true, 195, OptionalLong.of(20), 4, 2).content();
    }

    Element content() {
        if (!visible) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        if (left >= 0) {
            String time = left == 0 ? "Ready" : (fear.isEmpty() ? "in ~" : "in ") + SkyblockCalendar.countdown(Duration.ofSeconds(left));
            rows.add(Ui.row("Next fear", time, left == 0 ? Tone.SUCCESS : Tone.NEUTRAL));
        }
        if (fear.orElse(0) > 0) rows.add(Ui.row("Fear stat", Long.toString(fear.getAsLong())));
        if (fears > 0) rows.add(Ui.row("Fears met", Long.toString(fears)));
        if (math > 0) rows.add(Ui.row("Math solved", Long.toString(math)));
        if (left >= 0 && fear.isEmpty()) rows.add(Ui.hint("Turn on Fear under Stats in /tab for the exact time"));
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Element.EMPTY, rows);
    }
}
