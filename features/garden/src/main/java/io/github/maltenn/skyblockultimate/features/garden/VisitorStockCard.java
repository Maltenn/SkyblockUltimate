package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.VisitorStockBook.*;

final class VisitorStockCard {
    /** The flag of a row whose sack count is not known at all. */
    static final String NO_SACKS = "Open your sacks to count them";

    static Element panel(Visitor visitor, int limit) {
        return panel(visitor, limit, true);
    }

    static Element panel(Visitor visitor, int limit, boolean cost) {
        if (visitor == null) return Element.EMPTY;
        if (visitor.skipped()) return Ui.card("What you have", Ui.hint("Left out in the settings"));
        List<Element> lines = new ArrayList<>();
        long missing = visitor.rows().stream().mapToLong(Row::missing).sum();
        String hint = visitor.stale() ? "Open the offer again" : "";
        int shown = 0;
        for (Row row : visitor.rows()) {
            if (++shown > limit) break;
            boolean flagged = !row.flag().isEmpty();
            Tone tone = flagged || visitor.stale() ? Tone.WARNING
                    : row.missing() == 0 ? Tone.SUCCESS : Tone.WARNING;
            lines.add(Ui.row(row.name(), (flagged && !row.flag().equals("Sacks not read") ? "~" : "")
                    + grouped(row.have()) + "/" + grouped(row.need()), tone));
            if (!visitor.stale() && row.crafting()) {
                var plan = row.plan();
                long buy = plan.rawMissing().values().stream().mapToLong(Long::longValue).sum();
                if (plan.craftableNow()) lines.add(Ui.chip("You can craft it", Tone.SUCCESS));
                else if (buy > 0) lines.add(Ui.row("Buy to craft", GardenHud.compact(buy) + (buy == 1 ? " item" : " items")));
                if (cost && plan.complete()) savings(lines, plan.buyCost() - plan.craftCost());
            }
            if (!visitor.stale() && !row.shared().isEmpty()) hint = "Shared with " + row.shared();
            if (hint.isEmpty()) hint = row.flag();
        }
        if (!hint.isEmpty()) lines.add(Ui.hint(hint));
        return Ui.card(Ui.header("What you have", missing == 0 ? Ui.chip("Ready", Tone.SUCCESS)
                : Ui.chip("Missing " + grouped(missing), Tone.WARNING)), lines);
    }

    private static String grouped(long count) {
        return String.format(java.util.Locale.ROOT, "%,d", count);
    }

    private static void savings(List<Element> lines, double amount) {
        if (Math.round(amount) > 0) lines.add(Ui.hint("Craft saves " + GardenHud.compact(Math.round(amount))));
    }

    static Element hud(Result result, int limit, boolean cost) {
        if (result.shopping().isEmpty()) return Element.EMPTY;
        List<Element> lines = new ArrayList<>();
        for (Row row : result.shopping()) {
            if (lines.size() == limit) break;
            String value = (row.flag().isEmpty() ? "" : "~") + "×" + grouped(row.missing());
            if (cost && Math.round(row.cost()) > 0) value += " · " + GardenHud.compact(Math.round(row.cost()));
            lines.add(Ui.row(row.name(), value, row.flag().isEmpty() ? Tone.NEUTRAL : Tone.WARNING));
        }
        int more = result.shopping().size() - lines.size();
        if (more > 0) lines.add(Ui.hint("+" + more + " more"));
        if (cost && Math.round(result.cost()) > 0) lines.add(Ui.row("Total cost", (result.complete() ? "" : "~")
                + GardenHud.compact(Math.round(result.cost()))));
        long ready = result.visitors().values().stream().filter(Visitor::craftable).count();
        if (ready > 0) lines.add(Ui.chip("Craft for " + ready + (ready == 1 ? " visitor" : " visitors"), Tone.SUCCESS));
        if (!result.raw().isEmpty()) {
            lines.add(Ui.header("Buy for crafting"));
            result.raw().entrySet().stream().limit(limit)
                    .forEach(e -> lines.add(Ui.row(e.getKey(), "×" + grouped(e.getValue()))));
            if (result.raw().size() > limit) lines.add(Ui.hint("+" + (result.raw().size() - limit) + " more"));
        }
        if (cost && result.complete() && result.craftCost() >= 0)
            savings(lines, result.cost() - result.craftCost());
        if (result.unread() > 0) lines.add(Ui.hint(result.unread() + (result.unread() == 1 ? " offer" : " offers") + " not read yet"));
        if (result.shopping().stream().anyMatch(r -> r.flag().equals("Sacks not read")))
            lines.add(Ui.hint("Sacks not read"));
        if (!result.skipped().isEmpty()) lines.add(Ui.hint("Skipped " + String.join(", ", result.skipped())));
        result.visitors().values().stream().filter(Visitor::stale)
                .forEach(v -> lines.add(Ui.hint("Open the offer again: " + v.name())));
        long total = result.visitors().values().stream().filter(v -> !v.skipped()).count() + result.unread();
        return Ui.card(Ui.header("Shopping list", Ui.chip(result.covered() + "/" + total + " ready", Tone.NEUTRAL)), lines);
    }

    static Element preview() {
        var sample = new Visitor("Duke", List.of(new Row("Wheat", 3, 3, "", "", 0)), false, false);
        return hud(new Result(Map.of("Duke", sample), List.of(new Row("Enchanted Hay Bale", 28, 12, "", "", 32000),
                new Row("Fine Flour", 3, 0, "", "", 2100)), List.of(), 2, List.of(), false), 6, true);
    }
}
