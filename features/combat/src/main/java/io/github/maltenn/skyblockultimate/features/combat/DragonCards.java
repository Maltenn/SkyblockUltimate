package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;

final class DragonCards {
    record Card(Element content, Element details, boolean live) {
        Card(Element content, boolean live) { this(content, content, live); }
    }

    static Card preview() {
        return new Card(Ui.card(Ui.header("Old Dragon", Ui.chip("2 eyes", Tone.NEUTRAL)),
                List.of(Ui.row("Damage", "1.2M"), Ui.row("Weight", "270+"),
                        Ui.row("To Boots", "20 weight"), Ui.row("Eye cost", "2.6M"))), true);
    }

    /** While the altar fills: how many own eyes are enough at the place the player usually takes. */
    static Card altar(long total, long mine, long place) {
        int armor = 0;
        int pet = 0;
        for (var gate : DragonWeight.GATES) {
            if (gate.armor()) armor = Math.max(armor, gate.cost());
            if (gate.id().equals("ENDER_DRAGON;4")) pet = gate.cost();
        }
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Any armor", eyes(DragonWeight.eyesFor(armor, place))));
        rows.add(Ui.row("Legendary pet", eyes(DragonWeight.eyesFor(pet, place))));
        if (mine > 0) rows.add(Ui.row("You placed", Long.toString(mine)));
        return new Card(Ui.card(Ui.header("Altar " + total + "/8",
                Ui.chip("Usually ~#" + place, Tone.NEUTRAL)), rows), true);
    }

    private static String eyes(long count) {
        return count == 0 ? "no eye needed" : "~" + count + (count == 1 ? " eye" : " eyes");
    }

    private static String compact(long n) { return ShortNumber.of(n); }
    private static String signed(long n) { return (n < 0 ? "−" : "+") + compact(Math.abs(n)); }
    private static String title(DragonFight f) {
        return f.kind.label() + " Dragon" + (f.late ? " · joined late" : "");
    }

    private static String rank(DragonFight f) {
        return (f.place > 0 ? "#" + f.place + " · " : "") + "Weight "
                + f.weight().total() + (f.weight().minimum() ? "+" : "");
    }

    private static String flags(DragonFight f) {
        return (!f.reasons().isEmpty() ? " · incomplete" : "") + (f.unpriced() ? " · no price" : "");
    }

    private static List<DragonFight.Entry> items(DragonFight f) {
        var totals = new LinkedHashMap<String, DragonFight.Entry>();
        for (var e : f.entries) totals.merge(e.id(), e, (a, b) -> new DragonFight.Entry(a.id(), a.name(),
                a.count() + b.count(), a.coins() + b.coins(), a.source(), a.unpriced() || b.unpriced()));
        return totals.values().stream().sorted(Comparator.comparingLong(DragonFight.Entry::coins).reversed()).toList();
    }

    private static String amount(DragonFight.Entry e) {
        return "×" + e.count() + (e.coins() == 0 ? "" : " " + signed(e.coins())) + (e.unpriced() ? " no price" : "");
    }

    private static String qualified(DragonFight f) {
        return f.weight().qualified(f.kind).stream().map(g -> g.name() + " " + g.cost()).collect(Collectors.joining(" · "));
    }

    static Card build(DragonFight f, DragonLedger book) {
        var rows = new ArrayList<Element>();
        if (f.down == null) {
            var header = f.eyes == 0 ? Ui.header(title(f))
                    : Ui.header(title(f), Ui.chip(f.eyes + (f.eyes == 1 ? " eye" : " eyes"), Tone.NEUTRAL));
            if (f.damage > 0) rows.add(Ui.row("Damage", compact(Math.max(1, Math.round(f.damage)))
                    + (f.livePlace == 0 ? "" : " · " + f.standing())));
            long min = f.live();
            rows.add(Ui.row("Weight", f.livePlace == 0 ? min + "+" : "~" + min));
            DragonWeight.GATES.stream().filter(g -> g.allows(f.kind) && g.cost() > min).findFirst()
                    .ifPresent(g -> rows.add(Ui.row("To " + g.name(), (g.cost() - min) + " weight")));
            if (f.cost() > 0) rows.add(Ui.row("Eye cost", compact(f.cost())));
            if (f.unpriced()) rows.add(Ui.hint("No price for the eyes"));
            return new Card(Ui.card(header, rows), true);
        }
        var header = Ui.header(title(f) + flags(f), Ui.chip(rank(f), Tone.NEUTRAL));
        if (f.profit() != 0) rows.add(Ui.row("Profit", signed(f.profit()), f.profit() > 0 ? Tone.SUCCESS : Tone.DANGER));
        String costs = f.cost() > 0 ? "Eyes " + signed(-f.cost()) : "";
        if (f.loot() > 0) rows.add(Ui.row("Loot", signed(f.loot()) + (costs.isEmpty() ? "" : " · " + costs)));
        else if (!costs.isEmpty()) rows.add(Ui.row("Eyes", signed(-f.cost())));
        var content = Ui.card(header, List.copyOf(rows));
        // Reserve the visible details rows for totals. The hover has the unabridged lists.
        var details = new ArrayList<Element>();
        var session = book.stats(true);
        var profile = book.stats(false);
        var gates = f.weight().qualified(f.kind);
        int room = Ui.MAX_ROWS - (session.fights() > 0 ? 1 : 0) - (profile.fights() > 0 ? 1 : 0)
                - (gates.isEmpty() ? 0 : 1);
        for (var e : items(f)) {
            if (details.size() >= room) break;
            details.add(Ui.itemRow(e.id(), e.name(), amount(e)));
        }
        if (!gates.isEmpty()) details.add(Ui.row("Enough for", gates.reversed().stream().limit(2)
                .map(g -> g.name() + " " + g.cost()).collect(Collectors.joining(" · "))));
        if (session.fights() > 0) details.add(Ui.row("Session", stats(session)
                + (session.average() == 0 ? "" : " · " + signed(session.average()) + "/fight")));
        if (profile.fights() > 0) details.add(Ui.row("Profile", stats(profile)
                + Ui.perHour(session.rate(), "Profit " + signed(session.rate()))));
        return new Card(content, details.isEmpty() ? content : Ui.card(header, details), false);
    }

    private static String stats(DragonLedger.Stats s) { return split(s.fights(), s.profit()); }

    private static String split(long count, long profit) {
        return (profit == 0 ? "" : signed(profit) + " · ") + count + (count == 1 ? " fight" : " fights");
    }

    static String line(DragonFight f) {
        return title(f) + " · " + rank(f) + " · Profit " + signed(f.profit()) + flags(f);
    }

    static String hover(DragonFight f, DragonLedger book) {
        var lines = new ArrayList<String>();
        var w = f.weight();
        lines.add("Base " + w.base() + " · Eyes " + w.eyes() + (w.minimum() ? "" : " · Share " + w.share()
                + " (" + Math.round(f.damage) + " / " + Math.round(f.top) + ")"));
        if (f.eyes > 0) lines.add("Eyes " + f.eyes + " × " + (f.price.isPresent()
                ? compact(Math.round(f.price.getAsDouble())) + " = " + signed(-f.cost()) : "no price"));
        if (!qualified(f).isEmpty()) lines.add("Enough for · " + qualified(f));
        DragonWeight.GATES.stream().filter(g -> g.allows(f.kind) && g.cost() > w.total()).findFirst()
                .ifPresent(g -> lines.add(g.name() + " " + g.cost() + " needs " + (g.cost() - w.total()) + " more"));
        long highest = 0;
        for (var e : items(f)) {
            lines.add(e.name() + " " + amount(e));
            var role = DragonLoot.lookup(e.id(), f.kind, true, false);
            if (role != null && role.gate() != null) highest = Math.max(highest, role.gate().cost());
        }
        if (!w.minimum()) {
            var left = w.leftover(highest);
            lines.add("Fragments / enchanted pearls / pearls");
            lines.add("Expected ~" + left.fragments() + " / " + left.enchanted() + " / " + left.pearls());
            lines.add("Measured " + count(f, f.kind + "_FRAGMENT") + " / " + count(f, "ENCHANTED_ENDER_PEARL")
                    + " / " + count(f, "ENDER_PEARL"));
        }
        if (!f.reasons().isEmpty()) lines.add("Incomplete · " + String.join(", ", f.reasons()));
        var profile = book.stats(false);
        if (profile.paid() > 0) lines.add("With eyes · " + split(profile.paid(), profile.paidProfit()));
        if (profile.counted() > profile.paid()) lines.add("Without eyes · "
                + split(profile.counted() - profile.paid(), profile.profit() - profile.paidProfit()));
        String bucket = "kind." + f.kind.id();
        lines.add(f.kind.label() + " · " + split(book.store().total(bucket), book.store().total(bucket + ".profit")));
        long best = book.best("best_profit", 0);
        if (best != 0) lines.add("Best profit " + signed(best));
        return String.join("\n", lines);
    }

    private static long count(DragonFight f, String id) {
        return f.entries.stream().filter(e -> e.id().equals(id)).mapToLong(DragonFight.Entry::count).sum();
    }
}
