package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;

record BazaarLimitCard(BazaarLimitDay.Snapshot day, long limit, long warning) {
    static BazaarLimitCard preview() {
        return new BazaarLimitCard(new BazaarLimitDay.Snapshot(6.1e9, 3.2e9, 12, 1.4e9, 18720),
                15_000_000_000L, 80);
    }

    double percent() {
        return day.total() * 100 / limit;
    }

    long left() {
        return Math.max(0, limit - Math.round(day.total()));
    }

    String countdown() {
        long minutes = (day.seconds() + 59) / 60;
        return Format.shortNumber(minutes / 60) + "h " + Format.shortNumber(minutes % 60) + "m";
    }

    Element draw() {
        Tone tone = percent() >= 100 ? Tone.DANGER : warning > 0 && percent() >= warning ? Tone.WARNING : Tone.ACCENT;
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Left", Format.coins(left()) + " · resets in " + countdown()));
        rows.add(Ui.meter((float) Math.min(1, percent() / 100), tone));
        rows.add(Ui.row("Traded", Format.coins(day.bought()) + " bought · " + Format.coins(day.sold()) + " sold"));
        if (day.uncounted() > 0) rows.add(Ui.row("Not counted", Format.coins(day.uncounted())));
        String share = Format.shortNumber(Math.floor(percent())) + "% used";
        return Ui.card(Ui.header("Bazaar limit", Ui.value(share, tone == Tone.ACCENT ? Tone.NEUTRAL : tone)), rows);
    }
}
