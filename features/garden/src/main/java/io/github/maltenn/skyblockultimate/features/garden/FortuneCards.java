package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

import static io.github.maltenn.skyblockultimate.features.garden.FortuneSnapshot.*;

final class FortuneCards {
    private FortuneCards() {}

    record Card(String icon, Total total, int penalty, Breakdown breakdown, List<FortuneAdvice.Candidate> advice,
                List<TurboCrop> turbo) {
        Card(String icon, Total total, int penalty, Breakdown breakdown, List<FortuneAdvice.Candidate> advice) {
            this(icon, total, penalty, breakdown, advice, List.of());
        }
    }
    static final Card PREVIEW = new Card("wheat", new Total(564.1, Source.MENU, 0), 0,
            new Breakdown(List.of(new Row("Other", 327.1), new Row("Pet", 160), new Row("Armor", 77)), 327.1),
            FortuneAdvice.rank(3, 0, OptionalDouble.empty(), new Anita(12, 4, "2 Gold", 100), OptionalDouble.empty(),
                    OptionalDouble.empty()));

    static String number(double value) {
        if (Math.abs(value) >= 10) return Long.toString(Math.round(value));
        double rounded = Math.round(value * 10) / 10d;
        return rounded == (long) rounded ? Long.toString((long) rounded) : Double.toString(rounded);
    }

    private static String price(double coins) {
        if (coins >= 999_500_000) return number(coins / 1_000_000_000) + "B";
        if (coins >= 999_500) return number(coins / 1_000_000) + "M";
        if (coins >= 999.5) return number(coins / 1000) + "k";
        return number(coins);
    }

    private static String age(long seconds) {
        return SkyblockCalendar.rough(seconds);
    }

    static Element hud(Card card, boolean garden, boolean expanded) {
        if (!garden || card == null) return Element.EMPTY;
        if (card.total == null) return Ui.card(Ui.hint("Open Stats & Equipment for fortune"));
        var rows = new ArrayList<Element>();
        boolean menu = card.total.source() == Source.MENU;
        // Where it was read matters only once the menu reading is old.
        String old = menu && card.total.age() > 600 ? " · read " + age(card.total.age()) + " ago" : "";
        rows.add(Ui.itemRow(card.icon, "Fortune", Span.of(Long.toString(Math.round(card.total.value())), Tone.NEUTRAL.text()),
                Span.of(old, ThemeTokens.HUD_LABEL)));
        if (card.penalty > 0) {
            String effective = menu ? " · counts as " + number(card.total.effective(card.penalty)) : "";
            rows.add(Ui.row("Pests", "−" + card.penalty + "%" + effective, Tone.WARNING));
        }
        turbo(rows, card);
        if (expanded) details(rows, card, 3);
        return Ui.card(Element.EMPTY, rows);
    }

    private static void turbo(List<Element> rows, Card card) {
        for (var book : card.turbo) rows.add(Ui.row(book.title(), book.text(), Tone.WARNING));
    }

    private static void details(List<Element> rows, Card card, int limit) {
        for (var row : card.breakdown.rows()) {
            if (limit-- == 0) break;
            rows.add(Ui.row(row.label(), number(row.amount()).replace('-', '−'), row.warning() ? Tone.WARNING : Tone.NEUTRAL));
        }
        if (card.breakdown.other() <= -0.5) rows.add(Ui.hint("Gear changed since the menu"));
        boolean first = true;
        for (var option : card.advice) {
            String cost = option.cost();
            if (option.coins().isPresent()) {
                cost = price(option.per()) + " per Fortune" + (cost.isEmpty() ? "" : " · " + cost);
            }
            rows.add(Ui.row((first ? "Next · " : "") + option.step(), cost));
            first = false;
        }
    }

    static Element hover(String crop, Card card) {
        if (card == null || card.total == null) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        rows.add(Ui.row(crop, number(card.total.value())));
        turbo(rows, card);
        details(rows, card, Integer.MAX_VALUE);
        return Ui.card(Element.EMPTY, rows);
    }

    private static final int SHOWN = 5;

    static Element panel(FortuneSnapshot menu, String current) {
        if (menu == null) return Element.EMPTY;
        var totals = new ArrayList<Map.Entry<String, Double>>();
        for (String crop : FortuneRead.CROPS) {
            var total = FortuneBook.total(menu, crop, menu.time());
            if (total != null && total.value() > 0) totals.add(Map.entry(crop, total.value()));
        }
        if (totals.isEmpty()) return Element.EMPTY;
        totals.sort(Map.Entry.<String, Double>comparingByValue().reversed());
        var rows = new ArrayList<Element>();
        for (var entry : totals) {
            // The crops lie close together: the best few and the one on the field answer the question.
            if (rows.size() >= SHOWN && !entry.getKey().equals(current)) continue;
            rows.add(entry.getKey().equals(current) ? Ui.keyRow(entry.getKey(), number(entry.getValue()))
                    : Ui.row(entry.getKey(), number(entry.getValue())));
        }
        if (totals.size() > rows.size()) rows.add(Ui.hint("+" + (totals.size() - rows.size()) + " more"));
        return Ui.card(Ui.header("Farming Fortune"), rows);
    }
}
