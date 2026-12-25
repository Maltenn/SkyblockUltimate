package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

import static io.github.maltenn.skyblockultimate.features.garden.GardenHud.compact;

record VisitorLogCard(long accepted, long total, long profit, boolean incomplete,
                      long brass, long refused, String last) {
    private static String signed(long amount) {
        return (amount < 0 ? "-" : "+") + compact(Math.abs(amount));
    }

    static String lastText(VisitorTally.Recent recent) {
        return recent.name() + " " + (recent.profit().isPresent() ? signed(recent.profit().getAsLong())
                : recent.outcome().name().toLowerCase(Locale.ROOT));
    }

    Element hud() {
        return Ui.card(Ui.row("Accepted", String.format(Locale.US, "%,d of %,d visits", accepted, total)),
                Ui.row("Profit", (incomplete ? "~" : "") + signed(profit), profit < 0 ? Tone.DANGER : Tone.SUCCESS),
                Ui.row("Brass earned", compact(brass)), Ui.row("Refused", compact(refused)), Ui.row("Last visitor", last));
    }

    static Element panel(LogbookBook.Totals t) {
        return panel(t, List.of());
    }

    static Element panel(LogbookBook.Totals t, List<Element> below) {
        boolean complete = t.pagesRead() == t.pages();
        var chip = complete ? Ui.chip("All pages", Tone.SUCCESS)
                : Ui.chip(t.pagesRead() + "/" + t.pages() + " pages", Tone.WARNING);
        String rate = complete && t.visited() > 0 ? " · " + Math.round(t.accepted() * 100d / t.visited()) + "%" : "";
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Visited", number(t.visited())));
        rows.add(Ui.row("Accepted", number(t.accepted()) + rate));
        rows.add(Ui.row("Not accepted", number(t.open())));
        rows.add(Ui.row("Never accepted", number(t.never().size())));
        t.never().stream().limit(3).forEach(name -> rows.add(Ui.hint(name)));
        // Nothing about charming for the many players who never did it.
        if (t.charmed() > 0) rows.add(Ui.row("Charmed", number(t.charmed()) + " of " + number(t.entries())));
        rows.addAll(below);
        return Ui.card(Ui.header("Logbook", chip), rows);
    }

    private static String number(long n) {
        return String.format(Locale.US, "%,d", n);
    }

    static Element hover(String name, VisitorTally.History history, boolean charmed, long now) {
        long age = Math.max(0, now - history.time());
        String elapsed = age >= 86400 ? age / 86400 + "d" : age >= 3600 ? age / 3600 + "h"
                : age >= 60 ? age / 60 + "m" : age + "s";
        List<Element> rows = new ArrayList<>(List.of(Ui.row("Accepted", number(history.accepted())),
                Ui.row("Refused", number(history.refused())), Ui.row("Left", number(history.left())),
                Ui.row("Last seen", elapsed + " ago")));
        if (charmed) rows.add(Ui.row("Charmed", "Yes", Tone.SUCCESS));
        return Ui.card(name, rows.toArray(Element[]::new));
    }
}
