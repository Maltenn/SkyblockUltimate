package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.math.BigDecimal;
import java.util.ArrayList;

final class StackCard {
    record View(StackSets.SetInfo set, long count, long tenths, boolean decaying, long peak,
                long held, Double ferocity, double bonus, boolean hint) {}

    static final ValueKey<View> CARD = ValueKey.of("combat.stacks_card", View.class);
    static final View PREVIEW = new View(new StackSets.SetInfo("Dominus", "ᝐ", 10, 4, 4, true),
            8, 24, false, 10, 3, 120.0, 30, false);

    private StackCard() {}

    static Element content(ValueReader values) {
        return values.get(CARD).map(StackCard::render).orElse(Element.EMPTY);
    }

    private static String number(double value) {
        return BigDecimal.valueOf(value).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private static Element render(View v) {
        var rows = new ArrayList<Element>();
        var header = Ui.header("Combat");
        var set = v.set();
        if (set != null) {
            Tone tone = v.count() >= set.max() ? Tone.SUCCESS : v.decaying() ? Tone.WARNING : Tone.NEUTRAL;
            String title = "Stacks · " + set.name() + " " + set.symbol();
            // Without the armor's own text the maximum and the time are the usual ones, not read.
            String about = set.fromLore() ? "" : "~";
            String loss = "-1 in " + about + v.tenths() / 10 + "." + v.tenths() % 10 + "s";
            header = Ui.header(title, Ui.chip(v.count() + "/" + about + set.max() + " · " + loss, tone));
            rows.add(Ui.meter(Math.min(1f, (float) v.count() / set.max()), tone));
        }
        if (v.ferocity() != null) {
            String extra = v.bonus() > 0 ? " · +" + number(v.bonus()) + " from stacks" : "";
            rows.add(Ui.row("Ferocity", number(v.ferocity()) + extra, v.bonus() > 0 ? Tone.SUCCESS : Tone.NEUTRAL));
        }
        if (v.hint()) rows.add(Ui.hint("Add Ferocity to the Stats widget in /widget"));
        // The normal HUD keeps two lines. Leave fight history for details when Ferocity is shown.
        if (set != null) rows.add(Ui.hint("Most " + v.peak() + " stacks · full for " + v.held() + "s"));
        return Ui.card(header, rows);
    }
}
