package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.ArrayList;
import java.util.List;

record DianaMagicCard(boolean profile, boolean disabled, List<Row> rows) {
    record Row(DianaMagicReward reward, DianaMagicBook.Stats stats, boolean highlight) {}

    static DianaMagicCard preview() {
        var stats = DianaMagicBook.Stats.EMPTY.add(1, 566, false, 1, 0).add(1, 483, false, 2, 0);
        return new DianaMagicCard(false, false, List.of(new Row(DianaMagicReward.CHIMERA, stats, false)));
    }

    Element render(boolean expanded) {
        var header = Ui.header("Magic Find", Ui.chip(profile ? "all time" : "this event", Tone.ACCENT));
        if (disabled) return Ui.card(header, List.of(Ui.hint("Turn on Rare drops and restarts")));
        var body = new ArrayList<Element>();
        for (Row row : rows) {
            var s = row.stats;
            String reading = s.samples() == 0 ? (s.order() == 0 ? "none yet" : "unknown")
                    : s.samples() == 1 ? Long.toString(s.last()) : "last " + s.last() + " · best " + s.best();
            if (row.highlight) reading += " · new best";
            body.add(Ui.row(row.reward.title, reading, row.highlight ? Tone.SUCCESS : Tone.NEUTRAL));
            if (!expanded || s.order() == 0) continue;
            String average = s.samples() == 0 ? "" : "avg " + Math.round((double) s.sum() / s.samples()) + " · ";
            body.add(Ui.hint(average + s.drops() + (s.drops() == 1 ? " drop" : " drops")
                    + " · " + s.shared() + " shared"));
            Long trend = s.trend();
            if (trend != null) body.add(Ui.hint("Trend " + (trend > 0 ? "+" : trend < 0 ? "−" : "") + Math.abs(trend)));
        }
        // Keep the user-sized reward list together under the header when HUD rows fold.
        return Ui.card(header, List.of(new Element.Flow(false, body, Ui.ROW_GAP, Align.STRETCH)));
    }
}
