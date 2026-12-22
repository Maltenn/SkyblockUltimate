package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Locale;

final class SpookyCard {
    private SpookyCard() {}

    static Element content(ValueReader values) {
        if (!values.get(Spooky.SHOW).orElse(true)) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        if (values.get(Spooky.ACTIVE).orElse(false)) {
            long left = values.get(Spooky.SECONDS_LEFT).orElse(-1L);
            rows.add(Ui.row("Spooky", left < 0 ? "Active" : "ends in " + duration(left), Tone.NEUTRAL));
            if (left >= 0) rows.add(Ui.meter(Math.max(0, 1 - left / 3600f), Tone.INFO));
            long age = values.get(Spooky.SINCE_CHEST).orElse(0L);
            if (values.get(Spooky.CHEST_UP).orElse(false)) {
                String label = "party".equals(values.get(Spooky.LAST_CHEST).orElse("")) ? "Party chest" : "Chest";
                rows.addFirst(Ui.header(age + "s ago", Ui.chip(label, Tone.WARNING)));
            }
            long party = values.get(Spooky.PARTY_CHESTS).orElse(0L);
            long chests = values.get(Spooky.CHESTS).orElse(0L);
            if (chests > 0) rows.add(Ui.row("Chests", chests + (party > 0 ? " · " + party + " party" : "")));
            values.get(Spooky.GAP).ifPresent(gap ->
                    rows.add(Ui.hint("Last " + duration(age) + " ago · every ~" + duration(gap))));
            if (values.get(Spooky.SHOW_CANDY).orElse(true) && values.get(Spooky.CANDY_POINTS).orElse(0L) > 0) {
                rows.add(Ui.row("Candy", values.get(Spooky.CANDY_GREEN).orElseThrow() + " green · "
                        + values.get(Spooky.CANDY_PURPLE).orElseThrow() + " purple"));
                long gained = values.get(Spooky.GAIN).orElse(0L);
                rows.add(Ui.row("Points", values.get(Spooky.CANDY_POINTS).orElseThrow()
                        + (gained > 0 ? " · +" + gained : "")));
            }
        }
        values.get(Spooky.FINAL_CANDY).ifPresent(score -> rows.addFirst(Ui.row("Final",
                String.format(Locale.US, "%,d · #%,d", score, values.get(Spooky.FINAL_POSITION).orElseThrow()), Tone.SUCCESS)));
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Element.EMPTY, rows);
    }

    private static String duration(long seconds) {
        return SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
    }
}
