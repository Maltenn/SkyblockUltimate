package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.math.BigDecimal;
import java.util.ArrayList;

record MilestoneCard(int step, boolean counted, DungeonClass cls, Long next, boolean estimated, boolean boss,
                     boolean success, Long amount, String time, Long share) {
    static MilestoneCard preview() {
        return new MilestoneCard(2, false, DungeonClass.MAGE, 15_000_000L, false, false, false, null, null, null);
    }

    static String glyph(int step, boolean counted) {
        return step == 0 ? "0" : (counted ? "~" : "") + (char) ('❶' + step - 1);
    }

    String glyph() {
        return glyph(step, counted);
    }

    static String number(long value) {
        int scale = value >= 1_000_000_000 ? 9 : value >= 1_000_000 ? 6 : value >= 1000 ? 3 : 0;
        String unit = switch (scale) {
            case 9 -> "B";
            case 6 -> "M";
            case 3 -> "k";
            default -> "";
        };
        return BigDecimal.valueOf(value, scale).stripTrailingZeros().toPlainString() + unit;
    }

    static String goal(long value, boolean estimated) {
        return (estimated ? "~" : "") + number(value);
    }

    static Element content(ValueReader values) {
        return DungeonCard.alone(values, MilestoneCard::standalone);
    }

    private static Element standalone(ValueReader values) {
        boolean expanded = values.get(HudWidget.EXPANDED).orElse(false);
        return values.get(expanded ? ClassMilestone.DETAIL : ClassMilestone.CARD)
                .or(() -> values.get(ClassMilestone.CARD))
                .map(card -> card.render(expanded)).orElse(Element.EMPTY);
    }

    Element render(boolean expanded) {
        var rows = new ArrayList<Element>();
        if (success) rows.add(Ui.value("Reached", Tone.SUCCESS));
        else if (boss && step < 2) rows.add(Ui.row("Chest", "Needs ❷", Tone.WARNING));
        else if (next != null) rows.add(Ui.row("Next " + glyph(step + 1, false), "at " + goal(next, estimated)));
        if (expanded && amount != null) rows.add(Ui.row("Last", number(amount) + (time == null ? "" : " at " + time)));
        if (expanded && share != null) rows.add(Ui.row("Your share", share + "% of team"));
        return Ui.card(Ui.header("Milestone " + glyph(), cls == null ? Element.EMPTY : Ui.value(cls.display)), rows);
    }
}
