package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.Locale;

final class GiftCard {
    private GiftCard() {}

    static Element content(ValueReader values) {
        if (!values.get(Gifts.ACTIVE).orElse(false)) return Element.EMPTY;
        long unique = values.get(Gifts.UNIQUE).orElse(0L);
        long used = values.get(Gifts.USED).orElse(0L);
        long rewards = values.get(Gifts.REWARDS).orElse(0L);
        if (unique + used + rewards == 0) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        if (unique > 0) {
            long goal = values.get(Gifts.UNIQUE_GOAL).orElse(600L);
            rows.add(Ui.row("Unique", unique + "/" + goal));
            rows.add(Ui.meter(Math.min(1f, (float) unique / goal), Tone.INFO));
        }
        long cost = values.get(Gifts.COST).orElse(0L);
        if (used > 0) {
            rows.add(Ui.row("Used", used + (cost == 0 ? "" : " · −" + compact(cost))));
            var types = new ArrayList<Element>();
            values.get(Gifts.USED_WHITE).filter(n -> n > 0).ifPresent(n -> types.add(Ui.hint(n + " White")));
            values.get(Gifts.USED_GREEN).filter(n -> n > 0).ifPresent(n -> types.add(Ui.hint(n + " Green")));
            values.get(Gifts.USED_RED).filter(n -> n > 0).ifPresent(n -> types.add(Ui.hint(n + " Red")));
            values.get(Gifts.USED_PARTY).filter(n -> n > 0).ifPresent(n -> types.add(Ui.hint(n + " Party")));
            if (types.size() > 1) rows.addAll(types);
        }
        long gross = values.get(Gifts.COINS).orElse(0L) + values.get(Gifts.ITEM_VALUE).orElse(0L);
        if (rewards > 0) rows.add(Ui.row("Rewards", rewards + (gross == 0 ? "" : " · +" + compact(gross))));
        values.get(Gifts.UNPRICED).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.hint(n + " unpriced")));
        values.get(Gifts.XP).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.hint("+" + compact(n) + " XP")));
        if (gross > 0 || cost > 0) {
            long net = values.get(Gifts.NET).orElse(0L);
            rows.add(Ui.row("Net", (net < 0 ? "−" : "+") + compact(Math.abs(net)), net < 0 ? Tone.DANGER : Tone.SUCCESS));
        }
        values.get(Gifts.NORTH_STARS).filter(n -> n > 0).ifPresent(n ->
                rows.add(Ui.hint("+" + n + (n == 1 ? " North Star" : " North Stars"))));
        long santa = values.get(Gifts.REWARDS_SANTA).orElse(0L);
        return Ui.card(Ui.header("Gifts", santa > 0 ? Ui.chip(santa + " Santa", Tone.WARNING) : Element.EMPTY), rows);
    }

    private static String compact(long n) {
        if (n < 1000) return Long.toString(n);
        return n < 1_000_000 ? String.format(Locale.ROOT, "%.1fk", n / 1000d)
                : String.format(Locale.ROOT, "%.1fM", n / 1_000_000d);
    }
}
