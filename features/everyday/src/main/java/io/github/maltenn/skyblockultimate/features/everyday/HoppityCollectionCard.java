package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.features.everyday.RabbitFind.Outcome;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;

record HoppityCollectionCard(Element compact, Element details) {
    static final ValueKey<HoppityCollectionCard> VIEW =
            ValueKey.of("everyday.hoppity_collection.view", HoppityCollectionCard.class);

    static Element content(ValueReader reader) {
        return reader.get(VIEW).map(card -> reader.get(HudWidget.EXPANDED).orElse(false)
                ? card.details : card.compact).orElse(Element.EMPTY);
    }

    private static String amount(long value) {
        if (value >= 1_000_000_000) return String.format(Locale.ROOT, "%.1fB", value / 1e9);
        if (value >= 1_000_000) return String.format(Locale.ROOT, "%.1fM", value / 1e6);
        if (value >= 1_000) return String.format(Locale.ROOT, "%.1fk", value / 1e3);
        return Long.toString(value);
    }

    private static String totals(HuntStats.Year year) {
        StringJoiner result = new StringJoiner(" · ");
        for (Outcome outcome : Outcome.values()) {
            long count = year.count(outcome);
            if (count > 0) result.add(count + " " + (outcome == Outcome.DUPLICATE
                    ? "dupes" : outcome.name().toLowerCase(Locale.ROOT)));
        }
        return result.toString();
    }

    static HoppityCollectionCard preview() {
        var book = new RabbitBook();
        book.summary = new RabbitMenuRead.Summary(312, 512, 60.9, null, null);
        var year = new HuntStats.Year();
        year.outcomes.put(Rarity.RARE + "/" + Outcome.NEW, 23L);
        year.outcomes.put(Rarity.COMMON + "/" + Outcome.DUPLICATE, 41L);
        year.duplicateChocolate = 18_400_000;
        year.latest = "Fuzzy · Rare · new";
        return build(book, new HuntStats(), year, 0);
    }

    static HoppityCollectionCard build(RabbitBook book, HuntStats stats, HuntStats.Year year, long cap) {
        List<Element> rows = new ArrayList<>();
        Element header = Ui.header("Rabbits", book.summary == null ? Element.EMPTY
                : Ui.value(book.summary.found() + "/" + book.summary.total()
                + (book.added > 0 ? " +" + book.added : "")));
        rows.add(Ui.hint(totals(year) + (year.duplicateChocolate > 0
                ? " · +" + amount(year.duplicateChocolate) + " from dupes" : "")));
        rows.add(Ui.hint("Last: " + year.latest));
        Element compact = Ui.card(header, List.copyOf(rows));

        for (Rarity rarity : Rarity.values()) {
            long fresh = year.outcomes.getOrDefault(rarity + "/NEW", 0L);
            long dupes = year.outcomes.getOrDefault(rarity + "/DUPLICATE", 0L);
            if (fresh + dupes > 0) rows.add(Ui.row(RabbitFind.title(rarity), fresh + " new · " + dupes + " dupes"));
        }
        year.sources.forEach((source, count) -> rows.add(Ui.row(RabbitFind.title(source), count.toString())));
        year.eggs.forEach((meal, count) -> rows.add(Ui.row(RabbitFind.title(meal) + " eggs", count.toString())));
        if (year.crushedChocolate > 0) rows.add(Ui.row("Crushed", amount(year.crushedChocolate)));
        if (year.multiplier > 0) rows.add(Ui.row("Multiplier", String.format(Locale.ROOT, "+%.3fx", year.multiplier)));
        long capped = book.capped(cap);
        if (book.counted() > 0) rows.add(Ui.hint(capped + " at cap · " + (book.counted() - capped) + " still gain"));
        var seen = new java.util.EnumMap<Rarity, Integer>(Rarity.class);
        long unknown = 0;
        for (var rabbit : book.rabbits.values()) {
            if (!rabbit.found()) continue;
            if (rabbit.rarity() == null) unknown++;
            else seen.merge(rabbit.rarity(), 1, Integer::sum);
        }
        if (book.summary != null) unknown += Math.max(0, book.found() - unknown
                - seen.values().stream().mapToInt(Integer::intValue).sum());
        seen.forEach((rarity, count) -> rows.add(Ui.row(RabbitFind.title(rarity) + " of seen", count.toString())));
        if (unknown > 0) rows.add(Ui.hint("Rarity of " + unknown + " rabbits unknown: open Hoppity's Collection"));
        stats.years.descendingMap().forEach((number, past) -> {
            if (!past.sources.isEmpty()) rows.add(Ui.row("Hunt #" + (number - 345), totals(past)));
            past.outside.forEach((source, count) -> rows.add(Ui.row("Y" + number + " outside · "
                    + RabbitFind.title(source), count.toString())));
        });
        return new HoppityCollectionCard(compact, Ui.card(header, rows));
    }
}
