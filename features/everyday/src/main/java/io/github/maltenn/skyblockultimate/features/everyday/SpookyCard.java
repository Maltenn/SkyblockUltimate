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
            rows.add(Ui.row("Spooky Festival", left < 0 ? "Now" : duration(left) + " left"));
            if (left >= 0) rows.add(Ui.meter(Math.max(0, 1 - left / 3600f)));
            long age = values.get(Spooky.SINCE_CHEST).orElse(0L);
            long party = values.get(Spooky.PARTY_CHESTS).orElse(0L);
            long chests = values.get(Spooky.CHESTS).orElse(0L);
            if (chests > 0) rows.add(Ui.row("Chests", chests + (party > 0 ? " · " + party + " party" : "")));
            values.get(Spooky.GAP).ifPresent(gap -> {
                if (!values.get(Spooky.CHEST_UP).orElse(false)) rows.add(Ui.row("Last chest", duration(age) + " ago"));
                rows.add(Ui.row("Avg time between", "~" + duration(gap)));
            });
            if (values.get(Spooky.SHOW_CANDY).orElse(true) && values.get(Spooky.CANDY_POINTS).orElse(0L) > 0) {
                rows.add(Ui.row("Candy", values.get(Spooky.CANDY_GREEN).orElseThrow() + " green · "
                        + values.get(Spooky.CANDY_PURPLE).orElseThrow() + " purple"));
                long gained = values.get(Spooky.GAIN).orElse(0L);
                long points = values.get(Spooky.CANDY_POINTS).orElseThrow();
                rows.add(Ui.row("Candy points", number(points) + (gained > 0 ? " · last +" + number(gained) : "")));
                goals(rows, points, left, values.get(Spooky.NIGHT).orElse(null));
            }
        }
        if (values.get(Spooky.ACTIVE).orElse(false) && values.get(Spooky.CHEST_UP).orElse(false)) {
            String label = "party".equals(values.get(Spooky.LAST_CHEST).orElse("")) ? "Party chest" : "Chest";
            rows.addFirst(Ui.row(label, SkyblockCalendar.countdown(values.get(Spooky.SINCE_CHEST).orElse(0L)) + " ago", Tone.SUCCESS));
        }
        values.get(Spooky.FINAL_CANDY).ifPresent(score -> rows.addFirst(Ui.row("Final",
                String.format(Locale.US, "%,d · #%,d", score, values.get(Spooky.FINAL_POSITION).orElseThrow()), Tone.SUCCESS)));
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Element.EMPTY, rows);
    }

    /** The next bracket with the pace it takes, and when the mobs with the most candy are out. Before the times of the festival. */
    private static void goals(ArrayList<Element> rows, long points, long left, Long night) {
        if (night != null) {
            rows.addFirst(Ui.row("Spooky mobs", night > 0 ? "in " + duration(night) : duration(-night) + " left",
                    night > 0 ? Tone.NEUTRAL : Tone.SUCCESS));
        }
        var next = SpookyBracket.after(points);
        if (next == null) return;
        long missing = next.points() - points;
        // The last minute is too short for a pace.
        String pace = left < 60 ? "" : " · " + number(Math.ceilDiv(missing * 60, left)) + "/min";
        rows.addFirst(Ui.row("To " + next.label(), number(missing) + pace));
    }

    private static String number(long n) {
        return String.format(Locale.US, "%,d", n);
    }

    private static String duration(long seconds) {
        return SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
    }
}
