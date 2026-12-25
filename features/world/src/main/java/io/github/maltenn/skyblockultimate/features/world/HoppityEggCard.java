package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.time.Duration;
import java.util.*;

record HoppityEggCard(List<String> rows, List<String> details) {
    static String time(long seconds) {
        if (seconds >= 60 && seconds < 3600) return seconds / 60 + "m";
        return SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
    }

    static HoppityEggCard create(EggClock clock, EggBook book, EggMeal next, long slots,
                                  Map<String, String> counts, String progress) {
        List<String> rows = new ArrayList<>();
        List<String> details = new ArrayList<>();
        for (var meal : EggMeal.values()) {
            var state = book.state(meal, clock);
            long spawn = book.next(meal, clock);
            String left = time((spawn == 0 ? clock.end() : spawn) - clock.now());
            if (state == EggBook.State.READY) rows.add(meal.label + " · Ready · " + left + " left");
            String status = state == EggBook.State.UNKNOWN ? "not known" : state.name().toLowerCase(Locale.ROOT);
            details.add(meal.label + " · " + status + (spawn == 0 ? " · last one" : " · next " + left));
        }
        if (next != null) rows.add(next.label + " · in " + time(book.next(next, clock) - clock.now()));
        if (!progress.isEmpty()) rows.add(progress);
        details.add("Hunt ends · in " + time(clock.end() - clock.now()));
        details.add(slots > 0 ? "Hitman · " + slots + (slots == 1 ? " slot free" : " slots free")
                : slots == 0 ? "Hitman is full, missed eggs are lost" : "Hitman slots not read yet");
        counts.forEach((id, count) -> details.add(AreaList.island(id) + " · " + count + " found"));
        return new HoppityEggCard(rows, details);
    }

    Element render(boolean expanded) {
        return Ui.card("Hoppity eggs", (expanded ? details : rows).stream().map(HoppityEggCard::row).toArray(Element[]::new));
    }

    /** "Lunch · Ready · 12m left": the first part is the label, the rest its value. */
    private static Element row(String text) {
        int cut = text.indexOf(" · ");
        if (cut < 0) return Ui.hint(text);
        String value = text.substring(cut + 3);
        return Ui.row(text.substring(0, cut), value, value.startsWith("Ready") ? Tone.SUCCESS : Tone.NEUTRAL);
    }
}
