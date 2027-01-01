package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.TuningOverview.*;
import static io.github.maltenn.skyblockultimate.features.items.TuningReading.*;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

final class TuningCard {
    private TuningCard() {}

    static List<Stat> ranked(TuningBook book) {
        return book.stats.values().stream()
                .filter(s -> s.points().orElse(0) > 0 || (s.points().isEmpty() && s.bonus().orElse(0) > 0))
                .sorted(Comparator.comparingLong((Stat s) -> s.points().orElse(0)).reversed()).toList();
    }

    private static String bonus(TuningBook book, Stat stat) {
        return (book.approximate.contains(stat.key()) ? "~+" : "+")
                + BigDecimal.valueOf(stat.bonus().getAsDouble()).stripTrailingZeros().toPlainString();
    }

    /** Icon and name; a missing icon or a private-use glyph (only Hypixel's font draws it) shows the name alone. */
    static String label(Stat stat) {
        String icon = stat.icon();
        if (icon.isEmpty() || Character.getType(icon.codePointAt(0)) == Character.PRIVATE_USE) return stat.name();
        return icon + " " + stat.name();
    }

    static String summary(TuningBook book, List<Stat> stats) {
        return stats.stream().filter(s -> s.bonus().isPresent())
                .map(s -> bonus(book, s) + " " + label(s)).collect(Collectors.joining(", "));
    }

    private static Element header(ValueReader values) {
        Long free = values.get(UNSPENT).orElse(null);
        if (free == null) return Ui.header("Tuning", Ui.chip("Open it once", Tone.NEUTRAL));
        String prefix = values.get(EXACT).orElse(false) ? "" : "~";
        return Ui.header("Tuning", free > 0 ? Ui.chip(prefix + free + " unspent", Tone.WARNING)
                : Ui.chip(prefix + "All spent", Tone.SUCCESS));
    }

    static Element panel(TuningBook book, ValueReader values, Optional<Long> total, Optional<Long> next) {
        List<Element> rows = new ArrayList<>();
        if (book.stale) {
            rows.add(Ui.hint("Points changed: open Stats Tuning"));
            return Ui.card(header(values), rows);
        }
        for (Stat stat : ranked(book)) {
            String points = stat.points().isPresent() ? stat.points().getAsLong() + " " + Plural.of(stat.points().getAsLong(), "point") : "points unknown";
            rows.add(Ui.row(stat.name(),
                    points + (stat.bonus().isPresent() ? " · " + bonus(book, stat) : "")));
        }
        Long free = values.get(UNSPENT).orElse(null);
        book.assigned().ifPresent(spent -> {
            long limit = total.orElse(free == null ? 0 : spent + free);
            if (limit > 0) {
                rows.add(Ui.row("Spent", spent + "/" + limit));
                rows.add(Ui.meter(Math.min(1f, (float) spent / limit)));
            }
        });
        if (!book.loads.isEmpty()) rows.add(Ui.row("Templates", Integer.toString(book.loads.size())));
        if (free != null && free > 0) rows.add(Ui.hint("Click a stat to spend · sneak adds 10"));
        else next.ifPresent(ap -> rows.add(Ui.hint("Next point in " + ap + " AP")));
        return Ui.card(header(values), rows);
    }

    static Element hover(TuningBook book, Template template) {
        List<Element> rows = new ArrayList<>();
        boolean unknown = template.lines().isEmpty();
        int unchanged = 0;
        for (var change : book.diff(template)) {
            rows.add(Ui.row(book.stats.get(change.key()).name(), change.now() + " → " + change.then(),
                    change.now() > change.then() ? Tone.DANGER : Tone.SUCCESS));
        }
        for (TemplateLine line : template.lines()) {
            Stat stat = book.stats.get(line.key());
            if (line.points().isEmpty()) {
                rows.add(Ui.line(line.name()));
                unknown = true;
            } else if (stat == null || stat.points().isEmpty() || book.stale) {
                rows.add(Ui.row(line.name(), "unknown → " + line.points().getAsLong()));
            } else if (stat.points().equals(line.points())) unchanged++;
        }
        if (unchanged > 0) rows.add(Ui.row("Unchanged", unchanged + (unchanged == 1 ? " stat" : " stats")));
        if (unknown) rows.add(Ui.hint("Points not shown here"));
        return Ui.card(template.slot() == book.selectedSlot
                ? Ui.header("Template", Ui.chip("Selected", Tone.ACCENT)) : Ui.header("Template"), rows);
    }

    static Element content(ValueReader values) {
        if (values.get(SkyblockValues.ISLAND).filter("rift"::equals).isPresent()) return Element.EMPTY;
        if (values.get(STALE).orElse(false)) return Ui.card(header(values), Ui.hint("Points changed: open Stats Tuning"));
        if (values.get(ASSIGNED).isEmpty() && values.get(UNSPENT).isEmpty() && values.get(BONUS).isEmpty()) {
            return Element.EMPTY;
        }
        return Ui.card(header(values), values.get(BONUS).stream().flatMap(s -> Arrays.stream(s.split(", ")))
                .limit(4).map(TuningCard::line).toList());
    }

    /** "+68 icon Strength" as a row. The icon stays out: the smooth font has none of the game's stat symbols. */
    private static Element line(String bonus) {
        String[] parts = bonus.split(" ", 2);
        if (parts.length < 2) return Ui.line(bonus);
        String name = parts[1];
        if (name.length() > 2 && !Character.isLetter(name.codePointAt(0)) && name.indexOf(' ') > 0) {
            name = name.substring(name.indexOf(' ') + 1);
        }
        return Ui.row(name, parts[0]);
    }
}
