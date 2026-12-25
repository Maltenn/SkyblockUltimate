package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ChestProfitLedger.*;

import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Predicate;

final class ChestProfitCard {
    static final String STAR = "★";

    private ChestProfitCard() {}

    static String number(double coins) {
        return ShortNumber.of(Math.round(coins)).replace('-', '−');
    }

    static String profit(Result r) {
        if (r.chest().opened()) return "Opened";
        if (!r.knownCost()) return "Unknown";
        return number(r.profit()) + (r.complete() ? "" : "+");
    }

    /** What fits on the chest's slot. */
    static Optional<String> slot(Result r) {
        if (r.chest().opened()) return Optional.of("✓");
        return r.knownCost() ? Optional.of(profit(r)) : Optional.empty();
    }

    private static Tone tone(Result r) {
        if (!r.complete() || r.chest().opened() || r.profit() == 0) return Tone.NEUTRAL;
        return r.profit() > 0 ? Tone.SUCCESS : Tone.DANGER;
    }

    private static Element summary(Ranking ranking, Result r, boolean favorite) {
        if (r.chest().opened()) return Ui.header(r.tier(), Ui.chip("Opened", Tone.NEUTRAL));
        String tier = favorite ? STAR + " " + r.tier() : r.tier();
        String chip = r == ranking.best() ? (r == ranking.second() ? "Best, also with key" : "Best")
                : r == ranking.second() ? "With key" : "";
        if (chip.isEmpty()) return Ui.row(tier, profit(r), tone(r));
        return Ui.header(tier, Element.row(4, Ui.chip(chip, Tone.ACCENT), Ui.value(profit(r), tone(r))));
    }

    /** What the panel knows besides prices: NPC prices in use, a chest not to reroll, and drops the player waits for. */
    record Notes(boolean npc, boolean keep, Predicate<Line> favorite, OptionalLong feathers) {
        static final Notes NONE = new Notes(false, false, line -> false, OptionalLong.empty());
    }

    private static Element line(Line line, Notes notes) {
        String name = notes.favorite().test(line) ? STAR + " " + line.name() : line.name();
        return switch (line.status()) {
            // The "+" on the profit says that something has no price.
            case UNKNOWN -> Ui.row(name, "");
            case NO_MARKET -> Ui.row(name, "Not sold");
            case IGNORED -> Ui.hint(name);
            case MINIMUM -> Ui.row(name, "at least " + number(line.value()));
            case PRICED -> Ui.row(name, number(line.value()));
        };
    }

    private static String quote(double cost) {
        return cost < 0 ? "Unknown" : number(cost);
    }

    private static void detail(List<Element> rows, Result r, boolean breakdown, Notes notes) {
        if (breakdown) r.lines().forEach(l -> rows.add(line(l, notes)));
        rows.add(Ui.row("Cost", quote(r.chest().coins())));
        if (r.key() != 0) rows.add(Ui.row("Key", quote(r.key())));
        if (r.feather() != 0) rows.add(Ui.row("Kismet", quote(r.feather())));
        // Without a cost there is no profit to name: the row above says why.
        if (r.knownCost() || r.chest().opened()) rows.add(Ui.row("Profit", profit(r), tone(r)));
    }

    static Element hover(Result r, Notes notes) {
        var rows = new ArrayList<Element>();
        detail(rows, r, true, notes);
        return Ui.card(Ui.header(r.tier()), rows);
    }

    private static final int BEST_LINES = 4;

    /** Whether the panel of the run already shows everything the card on this chest would. */
    static boolean listed(Ranking ranking, Result r) {
        return r == ranking.best() && r.lines().size() <= BEST_LINES && r.feather() == 0;
    }

    static Element panel(Ranking ranking, String floor, Result open, boolean breakdown, boolean hint) {
        return panel(ranking, floor, open, breakdown, hint, Notes.NONE);
    }

    static Element panel(Ranking ranking, String floor, Result open, boolean breakdown, boolean hint, Notes notes) {
        var rows = new ArrayList<Element>();
        if (open != null) {
            detail(rows, open, breakdown, notes);
            if (notes.keep()) rows.add(Ui.row("Reroll", "Keep this chest", Tone.SUCCESS));
            else if (hint) rows.add(Ui.row("Better reroll for", quote(ranking.featherPrice())));
            if (hint && !notes.keep() && notes.feathers().isPresent()) {
                long left = notes.feathers().getAsLong();
                rows.add(Ui.row("Kismet Feathers", Long.toString(left), left == 0 ? Tone.WARNING : Tone.NEUTRAL));
            }
        }
        for (var r : ranking.rows()) {
            if (r == open) continue;
            rows.add(summary(ranking, r, r.lines().stream().anyMatch(notes.favorite())));
            if (open == null && breakdown && r == ranking.best()) {
                r.lines().stream().sorted(Comparator.comparingDouble(Line::value).reversed())
                        .limit(BEST_LINES).forEach(l -> rows.add(line(l, notes)));
                if (r.lines().size() > BEST_LINES) rows.add(Ui.hint("+" + (r.lines().size() - BEST_LINES) + " more"));
                rows.add(Ui.row("Cost", quote(r.chest().coins())));
                if (r.key() != 0) rows.add(Ui.row("Key", quote(r.key())));
            }
        }
        if (ranking.best() == null && ranking.rows().stream().allMatch(Result::complete)) {
            rows.add(Ui.hint("Nothing worth opening"));
        }
        return Ui.card(Ui.header(open == null ? "Chest profit" : open.tier() + " Chest", Ui.value(notes.npc() ? floor + " · NPC prices" : floor)), rows);
    }
}
