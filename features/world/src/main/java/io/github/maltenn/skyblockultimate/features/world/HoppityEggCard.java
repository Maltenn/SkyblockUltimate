package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.time.Duration;
import java.util.*;

/**
 * What the card says, as numbers: it is made every second and its words only when it is drawn. Times are cut to what is
 * shown, so that two cards are equal as long as they read the same.
 */
record HoppityEggCard(List<Egg> eggs, EggMeal next, long ends, long slots, Map<String, String> counts, String progress) {
    /** {@code left} until it comes again, or until the Hunt ends when it was the {@code last} one. */
    record Egg(EggMeal meal, EggBook.State state, long left, boolean last) {}

    private static final EggMeal[] MEALS = EggMeal.values();

    static String time(long seconds) {
        if (seconds >= 60 && seconds < 3600) return seconds / 60 + "m";
        return SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
    }

    /** The shortest time that {@link #time} shows the same way. */
    static long shown(long seconds) {
        return seconds < 60 ? Math.max(0, seconds) : seconds - seconds % (seconds < 86_400 ? 60 : 3_600);
    }

    static HoppityEggCard create(EggClock clock, EggBook book, EggMeal next, long slots,
                                  Map<String, String> counts, String progress) {
        var eggs = new Egg[MEALS.length];
        for (var meal : MEALS) {
            long spawn = book.next(meal, clock);
            eggs[meal.ordinal()] = new Egg(meal, book.state(meal, clock),
                    shown((spawn == 0 ? clock.end() : spawn) - clock.now()), spawn == 0);
        }
        return new HoppityEggCard(List.of(eggs), next, shown(clock.end() - clock.now()), slots, counts, progress);
    }

    List<String> rows() {
        List<String> rows = new ArrayList<>();
        for (var egg : eggs) {
            if (egg.state == EggBook.State.READY) rows.add(egg.meal.label + " · Ready · " + time(egg.left) + " left");
        }
        if (next != null) rows.add(next.label + " · in " + time(eggs.get(next.ordinal()).left));
        if (!progress.isEmpty()) rows.add(progress);
        return rows;
    }

    List<String> details() {
        List<String> details = new ArrayList<>();
        for (var egg : eggs) {
            String status = egg.state == EggBook.State.UNKNOWN ? "not seen" : egg.state.name().toLowerCase(Locale.ROOT);
            details.add(egg.meal.label + " · " + status + (egg.last ? " · last one" : " · next " + time(egg.left)));
        }
        details.add("Hunt ends · in " + time(ends));
        details.add(slots > 0 ? "Hitman · " + slots + (slots == 1 ? " slot free" : " slots free")
                : slots == 0 ? "Hitman is full, missed eggs are lost" : "Hitman slots not read yet");
        counts.forEach((id, count) -> details.add(AreaList.island(id) + " · " + count + " found"));
        return details;
    }

    Element render(boolean expanded) {
        return Ui.card("Hoppity eggs", (expanded ? details() : rows()).stream().map(HoppityEggCard::row).toArray(Element[]::new));
    }

    /** "Lunch · Ready · 12m left": the first part is the label, the rest its value. */
    private static Element row(String text) {
        int cut = text.indexOf(" · ");
        if (cut < 0) return Ui.hint(text);
        String value = text.substring(cut + 3);
        return Ui.row(text.substring(0, cut), value, value.startsWith("Ready") ? Tone.SUCCESS : Tone.NEUTRAL);
    }
}
