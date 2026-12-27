package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.PowerStoneMath.*;
import static io.github.maltenn.skyblockultimate.features.items.PowerStoneReading.*;
import static io.github.maltenn.skyblockultimate.features.items.PowerStones.*;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.function.BiFunction;

record PowerStoneCard(Map<String, Power> powers, Set<String> approximate, Power selected, String focus,
                      Power best, Double lead, Map<String, String> favorites, long learned, long total,
                      Map<String, Double> costs, Double sum, boolean prices, Map<String, String> sources) {
    private static String label(String key) {
        if (key.isEmpty()) return "Focus";
        return Character.toUpperCase(key.charAt(0)) + key.substring(1).replace('_', ' ');
    }

    private static String number(double value, boolean signed) {
        return (signed && value > 0 ? "+" : "") + BigDecimal.valueOf(value)
                .setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private String prefix(Power power) {
        return power != null && approximate.contains(key(power.name())) ? "~" : "";
    }

    private String delta(Power power, double value) {
        return (prefix(selected).isEmpty() ? prefix(power) : "~") + number(value, true);
    }

    private static String stat(Change c) {
        return c.name() + (c.unique() ? " ★" : "");
    }

    private static String coins(Double value) {
        return value == null ? "no price" : Format.coins(value) + " coins";
    }

    /** @param missing told each missing power's row and its name */
    Element panel(boolean guide, BiFunction<Element, String, Element> missing) {
        List<Element> rows = new ArrayList<>();
        if (guide) {
            rows.add(Ui.row("Learned powers", learned + "/" + total));
            if (prices && total > learned) {
                if (sum != null) rows.add(Ui.row("All missing", coins(sum)));
                if (!costs.isEmpty()) {
                    rows.add(Ui.hint(sum == null ? "Cheapest with a price" : "Cheapest"));
                    costs.entrySet().stream().sorted(Map.Entry.comparingByValue()).limit(3).forEach(power -> rows.add(missing.apply(
                            Ui.row(power.getKey(), coins(power.getValue())),
                            power.getKey())));
                }
            }
            return Ui.card(Ui.header("Power Stones"), rows);
        }
        if (selected != null) {
            rows.add(Ui.row("Selected", selected.name(), Tone.ACCENT));
            diff(selected, null).stream().limit(3).forEach(c ->
                    rows.add(Ui.row(stat(c), prefix(selected) + number(c.delta(), true))));
        } else rows.add(Ui.hint("Selected power unknown"));
        if (best != null) {
            rows.add(Ui.hint("Best for " + label(focus)));
            rows.add(Ui.row(best.name(), lead == null ? prefix(best) + number(amount(best, focus), false)
                    : delta(best, lead) + " vs selected", Tone.SUCCESS));
        }
        if (!favorites.isEmpty()) rows.add(Ui.hint("Favorites · " + label(focus)));
        favorites.forEach((name, display) -> {
            var p = powers.get(name);
            if (p == null) rows.add(Ui.hint(display + " · not seen yet"));
            else if (p.lockedFor(selected)) rows.add(Ui.hint(p.name() + " · locked"));
            else rows.add(Ui.row(p.name(), !p.hasStats() || focus.isEmpty() ? "" : prefix(p) + number(amount(p, focus), false)));
        });
        if (total > 0) rows.add(Ui.hint(learned + "/" + total + " powers learned"));
        return Ui.card(Ui.header("Power Stones"), rows);
    }

    Element hover(Reading page, int slot, boolean shift) {
        for (var entry : page.entries())
            if (entry.slot() == slot && !entry.learned()) return hover(entry);
        for (var p : page.powers())
            if (p.slot() == slot) return hover(powers.get(key(p.name())), shift);
        return Element.EMPTY;
    }

    private Element hover(Power p, boolean shift) {
        var rows = new ArrayList<Element>();
        if (p.lockedFor(selected)) return Ui.card(p.name(), Ui.hint("Locked"));
        if (!p.hasStats()) return Ui.card(p.name(), Ui.hint("No stats read"));
        boolean absolute = shift || selected == null || !selected.hasStats();
        var changes = diff(p, absolute ? null : selected);
        rows.add(Ui.hint(absolute ? "Stats" : "vs " + selected.name()));
        for (var c : changes) {
            String value = absolute ? prefix(p) + number(c.delta(), true) : delta(p, c.delta());
            rows.add(Ui.row(stat(c), value, c.delta() > 0 ? Tone.SUCCESS : Tone.DANGER));
        }
        if (changes.isEmpty()) rows.add(Ui.hint(absolute ? "No stats read" : "No change"));
        if (changes.stream().anyMatch(Change::unique)) rows.add(Ui.hint("★ Unique bonus"));
        return Ui.card(Ui.header(p.name()), rows);
    }

    private Element hover(GuideEntry entry) {
        var rows = new ArrayList<Element>();
        entry.stone().ifPresent(stone -> rows.add(Ui.row("Stone", stone)));
        if (prices && costs.get(entry.power()) != null) rows.add(Ui.row("9 stones", coins(costs.get(entry.power()))));
        if (prices && sources.containsKey(entry.power())) rows.add(Ui.row("9 stones", sources.get(entry.power())));
        entry.combat().ifPresent(level -> rows.add(Ui.row("Needs Combat", level)));
        var p = powers.get(key(entry.power()));
        if (p != null && p.hasStats() && !focus.isEmpty()) {
            rows.add(Ui.row(label(focus), prefix(p) + number(amount(p, focus), false)));
            if (selected != null && selected.hasStats()) {
                double change = amount(p, focus) - amount(selected, focus);
                rows.add(Ui.row("vs " + selected.name(), delta(p, change),
                        change < 0 ? Tone.DANGER : change > 0 ? Tone.SUCCESS : Tone.NEUTRAL));
            }
        }
        return Ui.card(Ui.header(entry.power()), rows);
    }

    static Element content(ValueReader values) {
        var rows = new ArrayList<Element>();
        values.get(SELECTED).ifPresent(name -> rows.add(Ui.row("Selected", name)));
        values.get(BEST).ifPresent(name -> rows.add(Ui.row("Best for " + label(values.get(FOCUS_VALUE).orElse("")), name)));
        values.get(MISSING).ifPresent(n -> rows.add(Ui.row("Not learned", n + (n == 1 ? " power" : " powers"))));
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Power Stones"), rows);
    }
}
