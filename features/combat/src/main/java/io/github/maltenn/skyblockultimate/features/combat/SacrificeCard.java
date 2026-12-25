package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

record SacrificeCard(Element content, Element details) {
    static SacrificeCard preview() {
        var card = Ui.card(Ui.row("Wise Dragon Helmet", "25 essence · −120k", Tone.WARNING),
                Ui.row("Session", "×3 · 75 essence"), Ui.row("Session profit", "−250k", Tone.WARNING));
        return new SacrificeCard(card, card);
    }

    private static String coins(OptionalDouble net, boolean show) {
        if (!show || net.isEmpty()) return "";
        long value = Math.round(net.getAsDouble());
        if (value == 0) return "";
        return " · " + (value < 0 ? "−" : "+") + ShortNumber.of(Math.abs(value));
    }

    private static String summary(SacrificeBook.Stats stats, boolean show) {
        return "×" + stats.count() + " · " + stats.essence() + " essence" + coins(stats.net(), show);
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
                    summary(stats, false) + Ui.perHour(rate, Long.toString(Math.round(rate))));
            String net = coins(stats.net(), show);
            var profit = net.isEmpty() ? Element.EMPTY : Ui.row(current ? "Session profit" : "All time profit",
                    net.substring(3), stats.net().getAsDouble() < 0 ? Tone.WARNING : Tone.SUCCESS);
            if (current && missing == Element.EMPTY) compact = profit == Element.EMPTY ? total : profit;
            rows.add(total);
            rows.add(profit);
            if (show && book.read("unpriced_essence", current) > 0)
                rows.add(Ui.row("Unpriced", "Dragon Essence"));
            for (var item : book.top(current)) {
                String text = summary(item, show);
                if (show && item.net().isEmpty()) text += " · unpriced";
                rows.add(Ui.row(item.name(), text));
            }
            for (String name : book.names("loot")) {
                long amount = Math.round(book.read("loot:" + name, current));
                if (amount > 0) rows.add(Ui.row(name, "×" + amount
                        + (show && book.read("unpriced:" + name, current) > 0 ? " · unpriced" : "")));
            }
            details.add(Element.column(Ui.ROW_GAP, rows));
        }
        return new SacrificeCard(Ui.card(result, compact), Ui.card(Element.EMPTY, details));
    }
}
