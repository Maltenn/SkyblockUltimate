package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

record VolcanoCard(String status, boolean erupting, String age, VolcanoBook.Phase phase,
                   String estimate, String before, List<String> hints) {
    static VolcanoCard of(VolcanoBook.Reading current, VolcanoBook.Reading previous,
                          VolcanoBook.Window window, List<String> hints) {
        String age = window.phase() == VolcanoBook.Phase.NONE ? duration(current) : "";
        String before = previous == null ? "" : words(previous.status()) + " · " + duration(previous);
        return new VolcanoCard(current.status(), current.erupting(), age, window.phase(),
                estimate(window.left()), before, hints);
    }

    static String estimate(long millis) {
        return "~" + Math.ceilDiv(millis, 60_000L) + "m";
    }

    private static String duration(VolcanoBook.Reading reading) {
        long seconds = reading.age() / 1000;
        String time = SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
        return time + (reading.sinceKnown() ? "" : "+");
    }

    /** "ACTIVE" as the cards write it: "Active". */
    static String words(String capitals) {
        return capitals.isEmpty() ? capitals
                : capitals.charAt(0) + capitals.substring(1).toLowerCase(java.util.Locale.ROOT);
    }

    /** "Moldfin SILVER" as the cards write it: "Moldfin Silver". */
    static String tierWords(String fish) {
        int tier = fish.lastIndexOf(' ') + 1;
        return fish.substring(0, tier) + words(fish.substring(tier));
    }

    Element render(boolean expanded) {
        List<Element> rows = new ArrayList<>();
        rows.add(switch (phase) {
            case NONE -> Ui.row("Changed", age + " ago", Tone.NEUTRAL);
            case WAITING -> Ui.row("Gusher", "in " + estimate, Tone.INFO);
            case OPEN -> Ui.row("Gusher", "Open · " + estimate + " left", Tone.SUCCESS);
        });
        if (expanded) {
            if (!before.isEmpty()) rows.add(Ui.row("Before", before, Tone.NEUTRAL));
            for (String line : hints) rows.add(Ui.hint(line));
        }
        return Ui.card(Ui.header("Volcano", Ui.value(words(status), erupting ? Tone.WARNING : Tone.ACCENT)), rows);
    }
}
