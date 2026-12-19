package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.MinionCosts.Requirement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.StringJoiner;

final class MinionCards {
    private MinionCards() {}

    private static String coins(OptionalDouble price) {
        return price.isPresent() ? Format.coins(price.getAsDouble()) : "no price";
    }

    private static void materials(List<Element> body, Requirement r, OptionalDouble price, long purse) {
        if (r.remaining() == 0) body.add(Ui.row("Needs", "Ready to craft", Tone.SUCCESS));
        else body.add(Ui.row("Needs", r.remaining() + " × " + r.itemName()));
        body.add(Ui.row("Cost now", coins(price), price.orElse(0) > purse ? Tone.WARNING : Tone.NEUTRAL));
    }

    static Element next(MinionMenuReading data, Requirement r, OptionalDouble price, long purse) {
        if (!data.hasData() || data.tier() >= 12) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        if (r != null) materials(rows, r, price, purse);
        var before = data.current();
        var after = data.next();
        double gain = 0;
        if (before.time().isPresent() && after.time().isPresent()) {
            double oldTime = before.time().getAsDouble();
            double newTime = after.time().getAsDouble();
            gain = 100 * (oldTime / newTime - 1);
            rows.add(Ui.row("Speed", String.format(Locale.ROOT, "%.1fs → %.1fs (%+.1f%%)", oldTime, newTime, gain)));
        }
        if (before.storage().isPresent() && after.storage().isPresent()) {
            rows.add(Ui.row("Storage", before.storage().getAsLong() + " → " + after.storage().getAsLong()));
        }
        if (gain > 0 && price.isPresent()) {
            rows.add(Ui.row("Coins per 1% speed", Format.coins(price.getAsDouble() / gain)));
        }
        if (data.tier() == 11) rows.add(Ui.hint("Tier XII is an NPC exchange, not a craft"));
        if (rows.isEmpty()) return Element.EMPTY;
        rows.add(Ui.hint("Open again after crafting to refresh"));
        return Ui.card(Ui.header("Next tier", Ui.value(data.name() + " " + Format.roman(data.tier() + 1))), rows);
    }

    static Element overview(MinionBook book, Prices prices, String source, int limit) {
        var data = book.crafted();
        int unique = data.uniqueCrafts();
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Next slot", CraftedMinions.nextSlot(unique)
                .map(s -> "at " + s.at() + " · " + s.remaining() + " to go").orElse("max")));
        var next = new HashMap<String, Integer>();
        data.icons().forEach((name, icon) -> icon.next().ifPresent(tier -> {
            if (tier < 12) next.put(name, tier);
        }));
        var ranked = MinionCosts.rank(book.learned(), next, prices, source, 128);
        if (!ranked.isEmpty()) rows.add(Ui.header("Cheapest upgrades"));
        for (var q : ranked.subList(0, Math.min(limit, ranked.size()))) {
            var r = q.requirement();
            rows.add(Ui.row(r.minion() + " " + Format.roman(r.tier()), coins(q.coins())));
        }
        rows.add(Ui.hint((next.size() - ranked.size()) + " not learned yet"));
        return Ui.card(Ui.header("Unique crafts " + unique + (data.complete() ? "" : "+")), rows);
    }

    static Element hover(CraftedMinions.Icon icon, Requirement r, OptionalDouble price, long now) {
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Crafted", ranges(icon)));
        int tier = icon.next().orElse(0);
        rows.add(Ui.row("Next tier", tier == 0 ? "Complete" : Format.roman(tier)));
        if (tier == 12) {
            rows.add(Ui.hint("Tier XII is an NPC exchange, not a craft"));
        } else if (tier != 0 && r != null && tier == r.tier()) {
            materials(rows, r, price, Long.MAX_VALUE);
            long age = Math.max(0, now - r.seenAtMillis());
            rows.add(Ui.hint("seen " + (age >= 86400000 ? age / 86400000 + " d" : SackCard.age(age)) + " ago"));
        } else if (tier != 0) {
            rows.add(Ui.hint("Open this minion to learn its next cost"));
        }
        return Ui.card(Ui.header(icon.name()), rows);
    }

    private static String ranges(CraftedMinions.Icon icon) {
        var result = new StringJoiner(", ").setEmptyValue("None");
        for (int i = 1; i <= icon.highest(); i++) {
            if (!icon.crafted().contains(i)) continue;
            int first = i;
            while (icon.crafted().contains(i + 1)) i++;
            result.add(Format.roman(first) + (i == first ? "" : "–" + Format.roman(i)));
        }
        return result.toString();
    }

    static Element island(MinionStatus status, List<MinionStatus.Entry> problems) {
        var header = Ui.header("Minions", Ui.value(status.placed() + "/" + status.slots() + " placed",
                status.placed() >= status.slots() ? Tone.SUCCESS : Tone.WARNING));
        List<Element> rows = new ArrayList<>();
        for (var e : problems.stream().limit(4).toList()) rows.add(Ui.row(e.label(), e.status(), Tone.DANGER));
        return Ui.card(header, rows);
    }
}
