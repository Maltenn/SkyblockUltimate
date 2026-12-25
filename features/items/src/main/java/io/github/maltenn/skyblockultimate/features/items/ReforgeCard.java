package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.features.items.ReforgeAdvice.Option;
import io.github.maltenn.skyblockultimate.features.items.ReforgeTable.Reforge;
import java.util.*;

final class ReforgeCard {
    private static final int SHOWN = 5;

    private ReforgeCard() {}

    private static String title(String focus) {
        return switch (focus) {
            case "damage" -> "Strength + Crit Damage";
            case "ehp" -> "Health + Defense";
            default -> Character.toUpperCase(focus.charAt(0)) + focus.substring(1).replace('_', ' ');
        };
    }

    private static String stat(String key, double delta) {
        String[] words = key.split("_");
        for (int i = 0; i < words.length; i++) words[i] = Character.toUpperCase(words[i].charAt(0)) + words[i].substring(1);
        return number(delta) + " " + String.join(" ", words);
    }

    private static String number(double delta) {
        return (delta > 0 ? "+" : "") + Format.shortNumber(delta);
    }

    private static String coins(OptionalDouble price) {
        return price.isPresent() ? Format.shortNumber(price.getAsDouble()) : "no price";
    }

    private static String details(Option option) {
        return coins(option.cost()) + (option.reforge().stone().isEmpty() ? " per roll" : "")
                + " · " + String.join(" · ", option.needs());
    }

    private static String diff(Option option) {
        if (option.diff().isEmpty()) return "same stats";
        return String.join(", ", option.diff().entrySet().stream().map(e -> stat(e.getKey(), e.getValue())).toList());
    }

    static List<TooltipLine> tooltip(SkyblockItem item, String selected, Prices prices, int rows, OptionalLong mining) {
        var options = ReforgeAdvice.rank(item, selected, prices, mining);
        if (options.isEmpty()) return List.of();
        var best = options.getFirst();
        var current = ReforgeAdvice.current(item);
        var lines = new ArrayList<TooltipLine>();
        String prefix = "Reforge: " + current.map(Reforge::name).orElse("none");
        if (!best.allowed()) {
            lines.add(new TooltipLine(prefix + " · " + best.needs().getFirst(), TooltipLine.YELLOW));
        } else if (current.filter(best.reforge()::equals).isPresent()) {
            lines.add(new TooltipLine(prefix + " · best for " + title(ReforgeAdvice.focus(item, selected)), TooltipLine.GREEN));
        } else {
            lines.add(new TooltipLine(prefix + " → " + best.reforge().name() + " " + diff(best), TooltipLine.AQUA));
        }
        for (var option : options.subList(0, Math.min(rows, options.size()))) {
            lines.add(new TooltipLine(option.reforge().name() + " · " + (option.allowed()
                    ? diff(option) + " · " + details(option) : String.join(" · ", option.needs())),
                    option.allowed() ? TooltipLine.GRAY : TooltipLine.YELLOW));
        }
        return lines;
    }

    static Element panel(SkyblockItem item, String current, String focus, List<Option> options,
                         boolean blacksmith, boolean stones, Optional<Reforge> target, OptionalDouble expected,
                         long rollCost, long rolls, double spent, Optional<String> warning,
                         boolean picked, Map<Element, Reforge> parts) {
        var rows = new ArrayList<Element>();
        warning.ifPresent(text -> rows.add(Ui.value(text, Tone.DANGER)));
        rows.add(Ui.row(item.name(), current.equals("none") ? "" : current));
        target.ifPresent(row -> rows.add(Ui.row("You want", row.name(), Tone.ACCENT)));
        if (!picked) rows.add(Ui.hint("Click one to aim for it"));
        if (expected.isPresent()) {
            double count = expected.getAsDouble();
            rows.add(Ui.hint("~" + (long) count + " rolls · ~" + Format.shortNumber(count * rollCost)
                    + " coins on average"));
        }
        if (rolls > 0) rows.add(Ui.row(rolls + (rolls == 1 ? " roll" : " rolls"), Format.shortNumber(spent) + " coins spent"));
        boolean one = !focus.equals("damage") && !focus.equals("ehp");
        best(rows, options.stream().filter(o -> !blacksmith || o.reforge().stone().isEmpty()).toList(), !blacksmith, one, parts);
        var stoned = options.stream().filter(o -> o.reforge().stone().isPresent()).toList();
        if (blacksmith && stones && !stoned.isEmpty()) {
            rows.add(Ui.header("Stones"));
            best(rows, stoned, true, one, parts);
        }
        return Ui.card(Ui.header("Reforge", Ui.chip(title(focus), Tone.ACCENT)), rows);
    }

    /** The best few; a reforge with the stats the item already has is no choice. */
    private static void best(List<Element> rows, List<Option> options, boolean costs, boolean one,
                             Map<Element, Reforge> parts) {
        var useful = options.stream().filter(o -> !o.allowed() || !o.diff().isEmpty()).toList();
        for (var option : useful.subList(0, Math.min(SHOWN, useful.size()))) add(rows, option, costs, one, parts);
        if (useful.size() > SHOWN) rows.add(Ui.hint("+" + (useful.size() - SHOWN) + " more"));
    }

    /** One stat is named by the card's chip. Two are named on a line of their own. */
    private static void add(List<Element> rows, Option option, boolean costs, boolean one,
                             Map<Element, Reforge> parts) {
        String name = option.reforge().name();
        if (!option.allowed()) {
            rows.add(Ui.row(name, option.needs().getFirst(), Tone.WARNING));
            return;
        }
        // A roll costs the same for every basic reforge, so only a stone's price tells them apart.
        String cost = costs && option.cost().isPresent() ? Format.shortNumber(option.cost().getAsDouble()) : "";
        var spans = new ArrayList<Span>();
        option.diff().forEach((key, value) -> spans.add(Span.of((spans.isEmpty() ? "" : "  ")
                + (one ? number(value) : stat(key, value)), (value > 0 ? Tone.SUCCESS : Tone.DANGER).text())));
        if (one) {
            if (!cost.isEmpty()) spans.add(Span.of(" · " + cost));
            choice(rows, Ui.row(name, spans.toArray(Span[]::new)), option, parts);
        } else {
            choice(rows, Ui.row(name, cost), option, parts);
            choice(rows, Ui.row("", spans.toArray(Span[]::new)), option, parts);
        }
    }

    /** A line a click aims with. */
    private static void choice(List<Element> rows, Element row, Option option, Map<Element, Reforge> parts) {
        parts.put(row, option.reforge());
        rows.add(row);
    }
}
