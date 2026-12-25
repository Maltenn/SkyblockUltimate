package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.features.items.ReforgeAdvice.Option;
import io.github.maltenn.skyblockultimate.features.items.ReforgeTable.Reforge;
import java.util.*;

final class ReforgeCard {
    private ReforgeCard() {}

    private static String title(String focus) {
        return switch (focus) {
            case "damage" -> "Strength + Crit Damage";
            case "ehp" -> "Health + Defense";
            default -> Character.toUpperCase(focus.charAt(0)) + focus.substring(1).replace('_', ' ');
        };
    }

    private static String stat(String key, double delta) {
        String shortName = switch (key) {
            case "strength" -> "Strength";
            case "crit_damage" -> "Crit Dmg";
            case "crit_chance" -> "Crit Chance";
            case "health" -> "Health";
            case "defense" -> "Defense";
            case "sea_creature_chance" -> "Sea Creature";
            case "fishing_speed" -> "Fish Speed";
            case "mining_speed" -> "Mine Speed";
            case "mining_fortune" -> "Fortune";
            case "farming_fortune" -> "Fortune";
            case "foraging_fortune" -> "Fortune";
            case "intelligence" -> "Intelligence";
            case "attack_speed" -> "Attack Speed";
            case "magic_find" -> "Magic Find";
            default -> title(key);
        };
        return (delta > 0 ? "+" : "") + Format.shortNumber(delta) + " " + shortName;
    }

    private static String coins(OptionalDouble price) {
        return price.isPresent() ? Format.shortNumber(price.getAsDouble()) : "no price";
    }

    private static String details(Option option) {
        return coins(option.cost()) + (option.reforge().stone().isEmpty() ? " per roll" : "")
                + " · " + String.join(" · ", option.needs());
    }

    private static String diff(Option option) {
        if (option.diff().isEmpty()) return "+0";
        return String.join(" ", option.diff().entrySet().stream().map(e -> stat(e.getKey(), e.getValue())).toList());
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
                         long rollCost, long rolls, double spent, Optional<String> warning, Prices prices,
                         boolean picked, Map<Element, Reforge> parts) {
        var rows = new ArrayList<Element>();
        warning.ifPresent(text -> rows.add(Ui.value(text, Tone.DANGER)));
        rows.add(Ui.row(item.name(), current));
        target.ifPresent(row -> rows.add(Ui.row("You want", row.name(), Tone.ACCENT)));
        if (!picked) rows.add(Ui.hint("Click one to aim for it"));
        if (expected.isPresent()) {
            double count = expected.getAsDouble();
            rows.add(Ui.hint("~" + (long) count + " rolls · ~" + Format.shortNumber(count * rollCost)
                    + " coins on average"));
        }
        if (blacksmith || rolls > 0) rows.add(Ui.row(rolls + " rolls", Format.shortNumber(spent) + " coins spent"));
        for (var o : options) {
            if (!blacksmith || o.reforge().stone().isEmpty()) rows.add(pick(row(o, false, prices), o, parts));
        }
        if (blacksmith && stones && options.stream().anyMatch(o -> o.reforge().stone().isPresent())) {
            rows.add(Ui.header("Stones", Ui.chip("stone / with fee", Tone.NEUTRAL)));
            for (var o : options) if (o.reforge().stone().isPresent()) rows.add(pick(row(o, true, prices), o, parts));
        }
        return Ui.card(Ui.header("Reforge", Ui.chip(title(focus), Tone.ACCENT)), rows);
    }

    private static Element pick(Element row, Option option, Map<Element, Reforge> parts) {
        if (option.allowed()) parts.put(row, option.reforge());
        return row;
    }

    private static Element row(Option option, boolean breakdown, Prices prices) {
        String name = option.reforge().name();
        if (!option.allowed()) return Ui.row(name, String.join(" · ", option.needs()), Tone.WARNING);
        var spans = new ArrayList<Span>();
        option.diff().forEach((key, value) -> spans.add(Span.of(stat(key, value) + " ",
                (value > 0 ? Tone.SUCCESS : Tone.DANGER).text())));
        if (spans.isEmpty()) spans.add(Span.of("+0 "));
        String price = breakdown ? coins(ReforgeAdvice.price(option.reforge(), prices)) + "/" : "";
        String info = coins(option.cost());
        if (option.reforge().stone().isEmpty()) info += " per roll";
        else {
            int end = option.needs().size() - (breakdown ? 1 : 0);
            for (String need : option.needs().subList(0, end)) info += " · " + need;
        }
        spans.add(Span.of(price + info));
        return Ui.row(name, spans.toArray(Span[]::new));
    }
}
