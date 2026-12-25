package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;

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
            rows.add(Ui.row("Unique players", unique + "/" + goal));
            rows.add(Ui.meter(Math.min(1f, (float) unique / goal), Tone.INFO));
        }
        long cost = values.get(Gifts.COST).orElse(0L);
        if (used > 0) {
            rows.add(Ui.row("Given", used + (cost == 0 ? "" : " · −" + compact(cost) + " coins")));
            var types = new ArrayList<String>();
            values.get(Gifts.USED_WHITE).filter(n -> n > 0).ifPresent(n -> types.add(n + " White"));
            values.get(Gifts.USED_GREEN).filter(n -> n > 0).ifPresent(n -> types.add(n + " Green"));
            values.get(Gifts.USED_RED).filter(n -> n > 0).ifPresent(n -> types.add(n + " Red"));
            values.get(Gifts.USED_PARTY).filter(n -> n > 0).ifPresent(n -> types.add(n + " Party"));
            if (types.size() > 1) rows.add(Ui.hint(String.join(" · ", types)));
        }
        long gross = values.get(Gifts.COINS).orElse(0L) + values.get(Gifts.ITEM_VALUE).orElse(0L);
        if (rewards > 0) rows.add(Ui.row("Rewards", rewards + (gross == 0 ? "" : " · +" + compact(gross) + " coins")));
        values.get(Gifts.REWARDS_SANTA).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row("Santa rewards", Long.toString(n))));
        values.get(Gifts.UNPRICED).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.hint(n + " unpriced")));
        values.get(Gifts.XP).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.hint("+" + compact(n) + " XP")));
        values.get(Gifts.NORTH_STARS).filter(n -> n > 0).ifPresent(n ->
                rows.add(Ui.hint("+" + n + (n == 1 ? " North Star" : " North Stars"))));
        long net = values.get(Gifts.NET).orElse(0L);
        return Ui.card(Ui.header("Gifts", gross == 0 && cost == 0 ? Element.EMPTY
                : Ui.value((net < 0 ? "−" : "+") + compact(Math.abs(net)) + " coins", net < 0 ? Tone.DANGER : Tone.SUCCESS)), rows);
    }

    private static String compact(long n) {
        return ShortNumber.of(n);
    }
}
