package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ChestProfitLedger.*;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

final class ChestProfitCard {
    private ChestProfitCard() {}

    static String number(double coins) {
        double magnitude = Math.abs(coins);
        if (magnitude < 1000) return Long.toString(Math.round(coins));
        int scale = magnitude >= 1e9 ? 3 : magnitude >= 1e6 ? 2 : 1;
        return String.format(Locale.ROOT, "%.1f", coins / Math.pow(1000, scale)).replace(".0", "")
                + " kmb".charAt(scale);
    }

    static String profit(Result r) {
        if (r.chest().opened()) return "Opened";
        if (!r.knownCost()) return "?";
        return number(r.profit()) + (r.complete() ? "" : "+");
    }

    private static Tone tone(Result r) {
        if (!r.complete() || r.chest().opened() || r.profit() == 0) return Tone.NEUTRAL;
        return r.profit() > 0 ? Tone.SUCCESS : Tone.DANGER;
    }

    private static Element summary(Ranking ranking, Result r) {
        if (r.chest().opened()) return Ui.header(r.tier(), Ui.chip("Opened", Tone.NEUTRAL));
        String chip = r == ranking.best() ? (r == ranking.second() ? "Best · 2nd with key" : "Best")
                : r == ranking.second() ? "2nd with key" : "";
        if (chip.isEmpty()) return Ui.row(r.tier(), profit(r), tone(r));
        return Ui.header(r.tier(), Element.row(4, Ui.chip(chip, Tone.ACCENT), Ui.value(profit(r), tone(r))));
    }

    private static Element line(Line line) {
        return switch (line.status()) {
            case UNKNOWN -> Ui.row(line.name(), "no price");
            case NO_MARKET -> Ui.row(line.name(), "not sold");
            case IGNORED -> Ui.hint(line.name());
            case MINIMUM -> Ui.row(line.name(), "at least " + number(line.value()));
            case PRICED -> Ui.row(line.name(), number(line.value()));
        };
    }

    private static String quote(double cost) {
        return cost < 0 ? "not known" : number(cost);
    }

    private static void detail(List<Element> rows, Result r, boolean breakdown) {
        if (breakdown) r.lines().forEach(l -> rows.add(line(l)));
        rows.add(Ui.row("Cost", quote(r.chest().coins())));
        if (r.key() != 0) rows.add(Ui.row("Key", quote(r.key())));
        if (r.feather() != 0) rows.add(Ui.row("Kismet", quote(r.feather())));
        rows.add(Ui.row("Profit", profit(r), tone(r)));
    }

    static Element hover(Result r) {
        var rows = new ArrayList<Element>();
        detail(rows, r, true);
        return Ui.card(Ui.header(r.tier()), rows);
    }

    static Element panel(Ranking ranking, String floor, Result open, boolean breakdown, boolean hint) {
        var rows = new ArrayList<Element>();
        if (open != null) {
            detail(rows, open, breakdown);
            if (hint) rows.add(Ui.row("Better reroll for", quote(ranking.featherPrice()), Tone.WARNING));
        }
        for (var r : ranking.rows()) {
            if (r == open) continue;
            rows.add(summary(ranking, r));
            if (open == null && breakdown && r == ranking.best()) {
                r.lines().stream().sorted(Comparator.comparingDouble(Line::value).reversed())
                        .limit(4).forEach(l -> rows.add(line(l)));
                if (r.lines().size() > 4) rows.add(Ui.hint("+" + (r.lines().size() - 4) + " more"));
                rows.add(Ui.row("Cost", quote(r.chest().coins())));
                if (r.key() != 0) rows.add(Ui.row("Key", quote(r.key())));
            }
        }
        if (ranking.best() == null && ranking.rows().stream().allMatch(Result::complete)) {
            rows.add(Ui.hint("Nothing worth opening"));
        }
        return Ui.card(Ui.header(open == null ? "Chests" : open.tier() + " Chest", Ui.value(floor)), rows);
    }
}
