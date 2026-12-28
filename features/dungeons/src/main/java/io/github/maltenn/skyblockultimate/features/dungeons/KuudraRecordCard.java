package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

record KuudraRecordCard(int tier, KuudraRecordBook.Stats stats) {
    static KuudraRecordCard preview() {
        var runs = List.of(new KuudraRecordRun(0, 5, 151400, -1, 4200000L),
                new KuudraRecordRun(0, 5, 158000, -1, null));
        return new KuudraRecordCard(5, new KuudraRecordBook.Stats(47, 46, 7230000, 3, 132000,
                0, 6, 158000L, 4200000L, -6100L, runs));
    }

    private static String time(Long millis) {
        return millis == null || millis < 0 ? "–" : KuudraSplitCard.clock(millis);
    }

    private static String coins(Long value) {
        return value == null ? "–" : ShortNumber.of(value.longValue());
    }

    static String line(int tier, KuudraRecordBook.Stats stats, List<KuudraRecordRun> newest) {
        var text = new StringBuilder("T" + tier + ": " + stats.runs() + (stats.runs() == 1 ? " run" : " runs"));
        if (stats.best() >= 0) text.append(" · best ").append(time(stats.best()));
        if (stats.typical() != null) text.append(" · typical ").append(time(stats.typical()));
        if (stats.unfinished() > 0) text.append(" · ").append(stats.unfinished()).append(" not finished");
        var last = new StringJoiner(", ", " · last ", "").setEmptyValue("");
        for (var run : newest) last.add(time(run.millis()) + (run.coins() == null ? "" : " (" + coins(run.coins()) + ")"));
        return text.append(last).toString();
    }

    Element render(boolean expanded) {
        // The HUD folds top-level sections after two (four in details).
        var sections = new ArrayList<Element>();
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Last", time(stats.latest())));
        rows.add(Ui.row("Best", time(stats.best())));
        rows.add(Ui.row("Typical time", time(stats.typical())));
        sections.add(new Element.Flow(false, rows, Ui.ROW_GAP, Align.STRETCH));
        if (expanded) {
            rows.clear();
            rows.add(Ui.row("Today", stats.today() + (stats.today() == 1 ? " run" : " runs")));
            rows.add(Ui.row("Paid chest", coins(stats.chest())));
            rows.add(Ui.row("Not finished", stats.unfinished() + " (" + stats.percent() + "%)"));
            Long delta = stats.trend();
            rows.add(Ui.row("Trend", delta == null ? "–" :
                    String.format(Locale.ROOT, "%+.1fs", delta / 1000.0).replace('-', '−'),
                    delta != null && delta < 0 ? Tone.SUCCESS : Tone.NEUTRAL));
            sections.add(new Element.Flow(false, rows, Ui.ROW_GAP, Align.STRETCH));
            rows.clear();
            for (var run : stats.last()) rows.add(Ui.value(time(run.millis()) + " · " + coins(run.coins())));
            if (!rows.isEmpty()) sections.add(Element.column(Ui.ROW_GAP, rows));
        }
        return Ui.card(Ui.header("Kuudra T" + tier, Ui.value(stats.runs() + (stats.runs() == 1 ? " run" : " runs"))), sections);
    }
}
