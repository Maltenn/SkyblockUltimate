package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

record SacrificeCard(Element content, Element details) {
    static SacrificeCard preview() {
        var card = Ui.card(Ui.row("Wise Dragon Helmet", "25 essence · −120k", Tone.WARNING),
                Ui.row("Session", "3× · 75 essence · −250k"));
        return new SacrificeCard(card, card);
    }

    /** The piece in your hand at the altar, before it is gone. */
    static Element before(String name, AltarEstimate estimate, boolean show) {
        var average = estimate.average();
        var first = Ui.row(name, estimate.essence() + " essence" + coins(estimate.net(), show),
                show && average.orElse(estimate.net().orElse(0)) < 0 ? Tone.WARNING : Tone.NEUTRAL);
        return Ui.card(Ui.header("Altar"), !show || average.isEmpty() ? List.of(first)
                : List.of(first, Ui.row("With an average bonus", signed(average.getAsDouble()))));
    }

    static String signed(double coins) {
        long value = Math.round(coins);
        return (value < 0 ? "−" : "+") + CompactNumber.format(Math.abs(value), 3);
    }

    private static String coins(OptionalDouble net, boolean show) {
        if (!show || net.isEmpty()) return "";
        long value = Math.round(net.getAsDouble());
        if (value == 0) return "";
        return " · " + (value < 0 ? "−" : "+") + CompactNumber.format(Math.abs(value), 3);
    }

    private static String summary(SacrificeBook.Stats stats, boolean show) {
        return stats.count() + "× · " + stats.essence() + " essence" + coins(stats.net(), show);
    }

    static SacrificeCard build(SacrificeBook book, boolean show) {
        var last = book.lastNet();
        var result = Ui.row(book.last(), book.lastEssence() + " essence" + coins(last, show),
                show && last.orElse(0) < 0 ? Tone.WARNING : Tone.NEUTRAL);
        var missing = show && !book.missing().isEmpty() ? Ui.row("Unpriced", book.missing()) : Element.EMPTY;
        var details = new ArrayList<Element>();
        details.add(result);
        details.add(missing);
        Element compact = missing;
        for (boolean current : List.of(true, false)) {
            var stats = book.stats("", current);
            if (stats.count() == 0) continue;
            var rows = new ArrayList<Element>();
            double rate = current ? book.rate() : 0;
            var total = Ui.row(current ? "Session" : "All time",
                    summary(stats, show) + Ui.perHour(rate, Long.toString(Math.round(rate))));
            if (current && missing == Element.EMPTY) compact = total;
            rows.add(total);
            if (show && book.read("unpriced_essence", current) > 0)
                rows.add(Ui.row("Unpriced", "Dragon Essence"));
            for (var item : book.top(current)) {
                String text = summary(item, show);
                if (show && item.net().isEmpty()) text += " · unpriced";
                rows.add(Ui.row(item.name(), text));
            }
            for (String name : book.names("loot")) {
                long amount = Math.round(book.read("loot:" + name, current));
                if (amount > 0) rows.add(Ui.row(name, amount + "×"
                        + (show && book.read("unpriced:" + name, current) > 0 ? " · unpriced" : "")));
            }
            details.add(Element.column(Ui.ROW_GAP, rows));
        }
        return new SacrificeCard(Ui.card(result, compact), Ui.card(Element.EMPTY, details));
    }
}
