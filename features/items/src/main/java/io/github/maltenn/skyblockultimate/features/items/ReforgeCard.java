package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.features.items.ReforgeAdvice.Option;
import io.github.maltenn.skyblockultimate.features.items.ReforgeTable.Reforge;
import java.util.*;

final class ReforgeCard {
    private static final int SHOWN = 3;

    private ReforgeCard() {}

    static String title(String focus) {
        return switch (focus) {
            case "damage" -> "Strength + Crit Damage";
            case "ehp" -> "Health + Defense";
            default -> Character.toUpperCase(focus.charAt(0)) + focus.substring(1).replace('_', ' ');
        };
    }

    /** A job as in "good for damage"; a stat the player picked already has its name. */
    private static String label(String job) {
        return job.equals("mage") || job.equals("tank") ? job + "s" : job;
    }

    static String stat(String key, double delta) {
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

    private static String details(Option option, StoneSource source) {
        String price = option.reforge().stone().isPresent() && source.noMarket() ? source.of(option.reforge())
                : coins(option.cost()) + (option.reforge().stone().isEmpty() ? " per roll" : "");
        return (price.isEmpty() ? "" : price + " · ") + String.join(" · ", option.needs());
    }

    private static String diff(Option option) {
        String stats = String.join(", ", option.diff().entrySet().stream().map(e -> stat(e.getKey(), e.getValue())).toList());
        if (option.extra().isEmpty()) return stats.isEmpty() ? "same stats" : stats;
        return stats.isEmpty() ? option.extra() : stats + ", " + option.extra();
    }

    /**
     * One line, and with Shift one more: what the best one costs and needs, and the names of the next ones. The item
     * has many other lines on Shift, and the card at the Blacksmith and the Anvil lists every choice with its stats.
     *
     * @param rows how many reforges to name with Shift held, 0 without it
     */
    static List<TooltipLine> tooltip(ReforgeVerdict verdict, StoneSource source, int rows) {
        var lines = new ArrayList<TooltipLine>();
        String prefix = "Reforge: " + verdict.current().map(Reforge::name).orElse("none");
        switch (verdict.state()) {
            case FITS -> lines.add(new TooltipLine(prefix + good(verdict.job()), TooltipLine.GREEN));
            case BETTER -> {
                var best = verdict.better().getFirst();
                lines.add(new TooltipLine(prefix + " → " + best.reforge().name() + " " + diff(best), TooltipLine.AQUA));
                if (rows > 0) {
                    var others = verdict.better().subList(1, Math.min(rows, verdict.better().size())).stream()
                            .map(option -> option.reforge().name()).toList();
                    lines.add(new TooltipLine(details(best, source)
                            + (others.isEmpty() ? "" : " · or " + String.join(", ", others)), TooltipLine.GRAY));
                }
            }
            // No advice, only what the stone does, which no stat shows.
            case UNSURE -> verdict.locked().map(o -> new TooltipLine(prefix + " · " + o.reforge().name() + " · "
                            + o.needs().getFirst(), TooltipLine.YELLOW))
                    .or(() -> verdict.current().flatMap(ReforgeJobs::bonus)
                            .map(bonus -> new TooltipLine(prefix + " · " + bonus.text(), TooltipLine.GRAY)))
                    .ifPresent(lines::add);
        }
        return lines;
    }

    private static String good(String job) {
        return job.isEmpty() ? "" : " · good for " + label(job);
    }

    /**
     * @param listed what to choose from
     * @param aim whether the player chooses here at all; not with a stone applied at the Blacksmith
     */
    static Element panel(SkyblockItem item, ReforgeVerdict verdict, String focus, List<Option> listed,
                         boolean blacksmith, boolean stones, boolean aim, Optional<Reforge> target, OptionalDouble expected,
                         long rollCost, long rolls, double spent, Optional<String> warning,
                         boolean picked, Map<Element, Reforge> parts, StoneSource source, ReforgeAdvice.Body body) {
        var rows = new ArrayList<Element>();
        warning.ifPresent(text -> rows.add(Ui.value(text, Tone.DANGER)));
        rows.add(Ui.row(item.name(), verdict.current().map(Reforge::name).orElse("")));
        if (!picked && verdict.state() == ReforgeVerdict.State.FITS && !verdict.job().isEmpty()) {
            rows.add(Ui.hint("Good for " + label(verdict.job())));
        } else {
            target.ifPresent(row -> rows.add(Ui.keyRow("You want", row.name())));
        }
        if (!aim) return Ui.card(Ui.header("Reforge"), rows);
        if (focus.equals("ehp")) rows.add(Ui.hint(weighed(body)));
        if (!picked) rows.add(Ui.hint("Click one to aim for it"));
        if (expected.isPresent()) {
            double count = expected.getAsDouble();
            rows.add(Ui.hint("~" + (long) count + " rolls · ~" + Format.shortNumber(count * rollCost)
                    + " coins on average"));
        }
        if (rolls > 0) rows.add(Ui.row(rolls + (rolls == 1 ? " roll" : " rolls"), Format.shortNumber(spent) + " coins spent"));
        boolean one = !focus.equals("damage") && !focus.equals("ehp");
        best(rows, listed.stream().filter(o -> !blacksmith || o.reforge().stone().isEmpty()).toList(), !blacksmith, one, parts, source);
        var stoned = listed.stream().filter(o -> o.reforge().stone().isPresent()).toList();
        if (blacksmith && stones && !stoned.isEmpty()) {
            rows.add(Ui.header("Stones"));
            best(rows, stoned, true, one, parts, source);
        }
        return Ui.card(Ui.header("Reforge", Ui.chip(title(focus), Tone.ACCENT)), rows);
    }

    /** How Health and Defense were put on one scale. */
    static String weighed(ReforgeAdvice.Body body) {
        return body.known() ? "For you 1 Defense is worth " + UpgradeWorth.percent(body.defenseWorth()) + " Health"
                : "Your stats are not known: Defense counts like Health";
    }

    /** The best few; a reforge with the stats the item already has is no choice. */
    private static void best(List<Element> rows, List<Option> options, boolean costs, boolean one,
                             Map<Element, Reforge> parts, StoneSource source) {
        var useful = options.stream().filter(o -> !o.allowed() || !o.diff().isEmpty() || !o.extra().isEmpty()).toList();
        int shown = Ui.shown(useful.size(), SHOWN);
        for (var option : useful.subList(0, shown)) add(rows, option, costs, one, parts, source);
        if (useful.size() > shown) rows.add(Ui.hint("+" + (useful.size() - shown) + " more"));
    }

    /** One stat is named by the card's chip. Two are named on a line of their own. */
    private static void add(List<Element> rows, Option option, boolean costs, boolean one,
                             Map<Element, Reforge> parts, StoneSource source) {
        String name = option.reforge().name();
        if (!option.allowed()) {
            rows.add(Ui.row(name, option.needs().getFirst(), Tone.WARNING));
            return;
        }
        // A roll costs the same for every basic reforge, so only a stone's price tells them apart.
        String cost = !costs ? "" : option.cost().isPresent() ? Format.shortNumber(option.cost().getAsDouble())
                : option.reforge().stone().isPresent() && source.noMarket() ? source.of(option.reforge()) : "";
        var spans = new ArrayList<Span>();
        option.diff().forEach((key, value) -> spans.add(Span.of((spans.isEmpty() ? "" : "  ")
                + (one ? number(value) : stat(key, value)), (value > 0 ? Tone.SUCCESS : Tone.DANGER).text())));
        if (one) {
            if (!cost.isEmpty()) spans.add(Span.of(" · " + cost));
            choice(rows, Ui.row(name, spans.toArray(Span[]::new)), option, parts);
        } else {
            // From the left, and in one line where nothing stands on the right.
            if (!cost.isEmpty()) choice(rows, Ui.row(name, cost), option, parts);
            else spans.addFirst(Span.of(name + "  "));
            // A stone such as Withered has no stats of its own, only what it does.
            if (spans.isEmpty()) choice(rows, Ui.hint(option.extra()), option, parts);
            else choice(rows, Ui.flat(spans.toArray(Span[]::new)), option, parts);
        }
    }

    /** A line a click aims with. */
    private static void choice(List<Element> rows, Element row, Option option, Map<Element, Reforge> parts) {
        parts.put(row, option.reforge());
        rows.add(row);
    }
}
