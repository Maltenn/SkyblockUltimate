package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaCrownCard.compact;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

record DianaHistoryCard(DianaArchive archive, DianaEvent chosen, String metric, int limit, Valuation today) {
    static DianaHistoryCard preview() {
        var events = new ArrayList<DianaEvent>();
        for (long coins : List.of(84L, 63L, 91L, 52L, 70L, 41L)) {
            events.add(new DianaEvent(421 - events.size(), events.isEmpty(), 1204, 25_320_000,
                    903, 8, 1, 0, 0, OptionalLong.of(coins * 1_000_000), 0,
                    Optional.of(new DianaEvent.Worth(coins * 950_000, Valuation.MARKET, 0)), List.of()));
        }
        return new DianaHistoryCard(new DianaArchive(List.copyOf(events), false, 600_000),
                events.getFirst(), "profit", 12, Valuation.MARKET);
    }

    private static String money(long value, Valuation valuation) {
        return compact(value) + (valuation == Valuation.NPC ? " NPC" : "");
    }

    private Valuation valuation() {
        return valuation(chosen);
    }

    private Valuation valuation(DianaEvent event) {
        return archive.historical() ? event.then().map(DianaEvent.Worth::valuation).orElse(today) : today;
    }

    private String averageMoney(long amount, String metric) {
        var bases = archive.eligible(metric).map(this::valuation).distinct().toList();
        return bases.size() > 1 ? compact(amount) + " mixed prices" : money(amount, bases.getFirst());
    }

    private static String count(long value) {
        return String.format(Locale.US, "%,d", value);
    }

    private Element header() {
        var number = archive.value(chosen, metric).orElse(0);
        Element value = number == 0 ? Element.EMPTY : Ui.value(switch (metric) {
            case "creatures" -> count(number);
            case "chimeras" -> number + "% Chimera";
            case "rate" -> money(number, valuation()) + "/h";
            case "burrow" -> money(number, valuation()) + " each";
            default -> money(number, valuation());
        });
        return Ui.header("Diana " + chosen.year(), chosen.running()
                ? Element.row(4, Ui.chip("Now", Tone.ACCENT), value) : value);
    }

    Element.Flow chart() {
        var events = archive.events();
        int size = Math.min(events.size(), limit);
        int start = Math.max(0, events.indexOf(chosen) + 1 - size);
        var visible = events.subList(start, start + size).reversed();
        long max = visible.stream().mapToLong(e -> archive.value(e, metric).orElse(0)).max().orElse(0);
        var best = archive.best(metric).orElse(null);
        var bars = new ArrayList<Element>();
        int pixels = 160 - (size - 1);
        for (int i = 0; i < size; i++) {
            var event = visible.get(i);
            int width = (i + 1) * pixels / size - i * pixels / size;
            var value = archive.value(event, metric);
            if (value.isEmpty()) {
                bars.add(new Element.Spacer(width, 1));
                continue;
            }
            var tone = event.equals(chosen) ? Tone.ACCENT : event.equals(best) ? Tone.SUCCESS : Tone.INFO;
            int height = Math.max(2, (int) Math.round(28.0 * value.getAsLong() / Math.max(1, max)));
            bars.add(new Element.Bar(1, width, height, tone.color(), ThemeTokens.BAR_TRACK));
        }
        return new Element.Flow(true, bars, 1, Align.END);
    }

    private Element burrows() {
        long each = chosen.perBurrow(archive.historical()).orElse(0);
        return chosen.burrows() == 0 ? Element.EMPTY : Ui.row("Burrows", count(chosen.burrows())
                + (each > 0 ? " · " + money(each, valuation()) + " each" : ""));
    }

    private void amounts(List<Element> rows) {
        String then = chosen.then().filter(w -> w.profit() > 0).map(w -> money(w.profit(), w.valuation())).orElse("");
        long current = chosen.today().orElse(0);
        if (!then.isEmpty()) rows.add(Ui.row("Back then", then + (current > 0 ? " · today " + money(current, today) : "")));
        else if (current > 0) rows.add(Ui.row("Today's prices", money(current, today)));

        long average = archive.average("profit").orElse(0);
        long profit = chosen.profit(archive.historical()).orElse(0);
        if (!chosen.running() && average > 0 && profit > 0) {
            long change = Math.round(100.0 * profit / average - 100);
            boolean mixed = chosen.then().filter(w -> w.valuation() != today).isPresent()
                    || archive.eligible("profit").anyMatch(e -> valuation(e) != valuation());
            rows.add(Ui.row("Average", averageMoney(average, "profit")
                    + (mixed ? "" : " · " + (change > 0 ? "+" : change < 0 ? "−" : "") + Math.abs(change) + "%")));
        }
        long rate = chosen.perHour(archive.historical()).orElse(0);
        if (rate > 0) {
            long mean = archive.average("rate").orElse(0);
            rows.add(Ui.row("Per hour", money(rate, valuation())
                    + (mean > 0 ? " · avg " + averageMoney(mean, "rate") : "")));
        }
    }

    private static void add(List<Element> rows, String name, long value) {
        if (value > 0) rows.add(Ui.row(name, count(value)));
    }

    private static String duration(long millis) {
        long minutes = millis / 60_000;
        return SkyblockCalendar.countdown(minutes == 0 ? Math.max(1, millis / 1000) : minutes * 60);
    }

    Element render(boolean expanded) {
        var rows = new ArrayList<Element>();
        boolean single = archive.events().size() == 1;
        rows.add(single ? burrows() : chart());
        if (expanded) {
            var details = new ArrayList<Element>();
            amounts(details);
            if (!single && chosen.burrows() > 0) details.add(burrows());
            if (chosen.millis() > 0) details.add(Ui.row("Time played", duration(chosen.millis())));
            add(details, "Mobs dug up", chosen.creatures());
            add(details, "Minos Inquisitor", chosen.inquisitors());
            if (chosen.chimeras() > 0 && chosen.chimeraRate().isPresent()) {
                long mean = archive.average("chimeras").orElse(0);
                details.add(Ui.row("Chimera", chosen.chimeraRate().getAsLong() + "% of them"
                        + (mean > 0 ? " · avg " + mean + "%" : "")));
            }
            add(details, "Sphinx", chosen.sphinxes());
            add(details, "Manticore", chosen.manticores());
            add(details, "King Minos", chosen.kings());
            int priced = 0;
            for (var row : chosen.items()) {
                if (row.count() == 0 || row.value() == 0) continue;
                if (row.value() > 0 && ++priced > 3) continue;
                details.add(Ui.itemRow(row.id(), DianaDrops.title(row.id()) + (row.shared() ? " (shared)" : ""),
                        "×" + count(row.count()) + " · " + (row.value() < 0 ? "no price" : money(row.value(), today))));
            }
            add(details, "No price known", chosen.unpriced());
            if (!details.isEmpty()) rows.add(Element.column(Ui.ROW_GAP, details));
        }
        return Ui.card(header(), rows);
    }

    String summary() {
        var text = new StringJoiner(" · ").add("Diana " + chosen.year());
        if (chosen.burrows() > 0) text.add(count(chosen.burrows()) + " " + Plural.of(chosen.burrows(), "burrow"));
        if (chosen.creatures() > 0) text.add(count(chosen.creatures()) + " " + Plural.of(chosen.creatures(), "mob"));
        chosen.then().ifPresent(w -> text.add("Back then " + money(w.profit(), w.valuation())));
        chosen.today().ifPresent(v -> text.add("Today " + money(v, today)));
        chosen.perHour().ifPresent(v -> text.add(money(v, today) + "/h"));
        return text.toString();
    }
}
