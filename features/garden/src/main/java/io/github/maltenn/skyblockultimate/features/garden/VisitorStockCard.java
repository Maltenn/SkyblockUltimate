package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;
import java.util.function.Predicate;
import static io.github.maltenn.skyblockultimate.features.garden.VisitorStockBook.*;

final class VisitorStockCard {
    /** The flag of a row whose sack count is not known at all. */
    static final String NO_SACKS = "Open your sacks to count them";

    static Element panel(Visitor visitor, int limit) {
        return panel(visitor, limit, true);
    }

    static Element panel(Visitor visitor, int limit, boolean cost) {
        return panel(visitor, limit, cost, name -> false, new IdentityHashMap<>());
    }

    /**
     * @param bazaar whether an item can be bought at the Bazaar on this profile
     * @param parts filled with what a click on a missing item does
     */
    static Element panel(Visitor visitor, int limit, boolean cost, Predicate<String> bazaar,
                         Map<Element, PanelPart> parts) {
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
            var line = Ui.row(row.name(), (flagged && !row.flag().equals(NO_SACKS) ? "~" : "")
                    + grouped(row.have()) + "/" + grouped(row.need()), tone);
            lines.add(line);
            if (row.missing() > 0) search(line, row.name(), bazaar, parts);
            if (!visitor.stale() && row.crafting()) {
                var plan = row.plan();
                long buy = plan.rawMissing().values().stream().mapToLong(Long::longValue).sum();
                if (plan.craftableNow()) lines.add(Ui.chip("You can craft it", Tone.SUCCESS));
                else if (buy > 0) lines.add(Ui.row("Missing to craft", GardenHud.compact(buy) + (buy == 1 ? " item" : " items")));
                if (cost && plan.complete()) savings(lines, plan.buyCost() - plan.craftCost());
            }
            if (!visitor.stale() && !row.shared().isEmpty()) hint = "Shared with " + row.shared();
            if (hint.isEmpty()) hint = row.flag();
        }
        visitor.rows().stream().map(Row::requirement).filter(need -> !need.isEmpty()).findFirst()
                .ifPresent(need -> lines.add(Ui.hint("Needs " + need)));
        if (!hint.isEmpty()) lines.add(Ui.hint(hint));
        return Ui.card(Ui.header("What you have", missing == 0 ? Ui.chip("Ready", Tone.SUCCESS)
                : Ui.chip("Missing " + grouped(missing), Tone.WARNING)), lines);
    }

    private static String grouped(long count) {
        return String.format(java.util.Locale.ROOT, "%,d", count);
    }

    /** One click opens the Bazaar search for this item, as the player would type it. */
    private static void search(Element line, String item, Predicate<String> bazaar, Map<Element, PanelPart> parts) {
        if (bazaar.test(item)) parts.put(line, new PanelPart(Optional.empty(), Optional.of(new MenuButton("visitor_bazaar",
                "Bazaar", "minecraft:emerald", "bz " + item, MenuButtons.State.NORMAL, false))));
    }

    /** What is still to buy, beside the Bazaar's own pages. The raw items replace what is better crafted. */
    static Element market(Result result, int limit, boolean cost, Predicate<String> bazaar,
                          Map<Element, PanelPart> parts) {
        List<Element> lines = new ArrayList<>();
        for (Row row : result.shopping()) {
            if (lines.size() == limit) break;
            String value = "×" + row.missing();
            if (cost && Math.round(row.cost()) > 0) value += " · " + GardenHud.compact(Math.round(row.cost()));
            var line = Ui.row(row.name(), value);
            lines.add(line);
            search(line, row.name(), bazaar, parts);
        }
        if (result.shopping().size() > limit) lines.add(Ui.hint("+" + (result.shopping().size() - limit) + " more"));
        if (!result.raw().isEmpty()) {
            lines.add(Ui.chip("Missing to craft", Tone.ACCENT));
            result.raw().entrySet().stream().limit(limit).forEach(entry -> {
                var line = Ui.row(entry.getKey(), "×" + entry.getValue());
                lines.add(line);
                search(line, entry.getKey(), bazaar, parts);
            });
        }
        if (parts.isEmpty()) return Element.EMPTY;
        lines.add(Ui.hint("Click to search"));
        return Ui.card("Visitors", lines.toArray(Element[]::new));
    }

    private static void savings(List<Element> lines, double amount) {
        if (Math.round(amount) > 0) lines.add(Ui.hint("Craft saves " + GardenHud.compact(Math.round(amount))));
    }

    static Element hud(Result result, int limit, boolean cost) {
        return hud(result, limit, cost, true);
    }

    /** @param guess whether to name what visitors with an unopened offer may ask for */
    static Element hud(Result result, int limit, boolean cost, boolean guess) {
        if (result.shopping().isEmpty()) return Element.EMPTY;
        List<Element> lines = new ArrayList<>();
        int shown = Ui.shown(result.shopping().size(), limit);
        for (Row row : result.shopping()) {
            if (lines.size() == shown) break;
            String value = (row.flag().isEmpty() ? "" : "~") + "×" + grouped(row.missing());
            lines.add(Ui.columns(row.name(), Ui.value(value, row.flag().isEmpty() ? Tone.NEUTRAL : Tone.WARNING),
                    Ui.value(cost && Math.round(row.cost()) > 0 ? GardenHud.compact(Math.round(row.cost())) : "")));
        }
        int more = result.shopping().size() - lines.size();
        if (more > 0) lines.add(Ui.hint("+" + more + " more"));
        if (cost && Math.round(result.cost()) > 0) lines.add(Ui.row("Total cost", (result.complete() ? "" : "~")
                + GardenHud.compact(Math.round(result.cost()))));
        long ready = result.visitors().values().stream().filter(Visitor::craftable).count();
        if (ready > 0) lines.add(Ui.chip("Craft for " + ready + (ready == 1 ? " visitor" : " visitors"), Tone.SUCCESS));
        if (!result.raw().isEmpty()) {
            lines.add(Ui.header("Missing for crafting"));
            int raw = Ui.shown(result.raw().size(), limit);
            result.raw().entrySet().stream().limit(raw)
                    .forEach(e -> lines.add(Ui.row(e.getKey(), "×" + grouped(e.getValue()))));
            if (result.raw().size() > raw) lines.add(Ui.hint("+" + (result.raw().size() - raw) + " more"));
        }
        if (cost && result.complete() && result.craftCost() >= 0)
            savings(lines, result.cost() - result.craftCost());
        var known = guess ? result.unopened().stream().filter(name -> !VisitorNeeds.items(name).isEmpty()).toList()
                : List.<String>of();
        if (!known.isEmpty()) {
            lines.add(Ui.hint("Usually ask for"));
            known.forEach(name -> lines.add(Ui.row(name, VisitorNeeds.text(name))));
        }
        int unknown = result.unread() - known.size();
        if (unknown > 0) lines.add(Ui.hint(unknown + (unknown == 1 ? " visitor" : " visitors") + " not opened yet"));
        if (result.shopping().stream().anyMatch(r -> r.flag().equals(NO_SACKS)))
            lines.add(Ui.hint(NO_SACKS));
        if (!result.skipped().isEmpty()) lines.add(Ui.hint("Left out: " + String.join(", ", result.skipped())));
        result.visitors().values().stream().filter(Visitor::stale)
                .forEach(v -> lines.add(Ui.hint("Open the offer again: " + v.name())));
        long total = result.visitors().values().stream().filter(v -> !v.skipped()).count() + result.unread();
        return Ui.card(Ui.header("Shopping list", Ui.chip(result.covered() + "/" + total + " ready", Tone.NEUTRAL)), lines);
    }

    static Element preview() {
        var sample = new Visitor("Duke", List.of(new Row("Wheat", 3, 3, "", "", 0)), false, false);
        return hud(new Result(Map.of("Duke", sample), List.of(new Row("Enchanted Hay Bale", 28, 12, "", "", 32000),
                new Row("Fine Flour", 3, 0, "", "", 2100)), List.of(), List.of("Farmhand"), List.of(), false, Map.of()), 6, true);
    }
}
