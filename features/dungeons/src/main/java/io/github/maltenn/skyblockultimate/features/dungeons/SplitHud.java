package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class SplitHud {
    static final ValueKey<Table> TABLE = ValueKey.of("dungeon.split_table", Table.class);

    private SplitHud() {}

    record Row(String name, long time, long best, long cumulative, long bestTotal) {
        Element compact(boolean live) {
            if (best == 0 || (!live && time == 0)) {
                return Ui.row(name, live && time == 0 ? "0.00s" : format(time));
            }
            long difference = time - best;
            return Ui.row(live ? name + "  " + (time == 0 ? "0.00s" : format(time)) : name,
                    String.format(Locale.ROOT, "%+.2fs vs best", difference / 1000.0),
                    difference < 0 ? Tone.SUCCESS : difference > 0 ? Tone.DANGER : Tone.NEUTRAL);
        }
    }

    record Table(List<Row> rows, int current, long sum) {
        Element card() {
            Row live = rows.get(current);
            List<Element> summary = new ArrayList<>();
            for (int i = 0; i < current; i++) {
                summary.add(rows.get(i).compact(false));
            }
            if (current + 1 < rows.size()) {
                Row next = rows.get(current + 1);
                summary.add(Ui.row("Next · " + next.name(), "best " + format(next.best())));
            }
            List<Element> details = new ArrayList<>();
            details.add(Ui.row("Split / best", "Total / best"));
            for (Row row : rows) {
                details.add(Ui.row(row.name() + "  " + format(row.time()) + " / " + format(row.best()),
                        format(row.cumulative()) + " / " + format(row.bestTotal())));
            }
            // Group related rows so the details key can expand even a nine-stage Master run.
            return Ui.card(live.compact(true), group(summary), group(details), Ui.row("Sum of best", format(sum)));
        }
    }

    private static Element group(List<Element> rows) {
        return new Element.Flow(false, rows, Ui.ROW_GAP, Align.STRETCH);
    }

    private static String format(long millis) {
        return millis <= 0 ? "–" : String.format(Locale.ROOT, "%.2fs", millis / 1000.0);
    }

    static Table snapshot(List<SplitCues.Step> steps, SplitRecords records, long[] marks, int index, long live) {
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < marks.length; i++) {
            long segment = i == index ? live : SplitRecords.segment(marks, i);
            rows.add(new Row(steps.get(i).name(), segment, records.segments[i], marks[i], records.cumulative[i]));
        }
        return new Table(List.copyOf(rows), index, records.sum());
    }

    static HudWidget widget() {
        return HudWidget.builder("dungeons.splits").hiddenByDefault()
                .name("hud.dungeons.splits")
                .placement(new Placement(new Placement.Target.Widget(Id.of("dungeons.score")),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, 0, 6, 1f))
                .content(v -> v.get(TABLE).map(Table::card).orElse(Element.EMPTY))
                .activity(TABLE)
                .preview(TABLE, new Table(List.of(new Row("Blood open", 24500, 25000, 24500, 25000),
                        new Row("Blood clear", 31000, 30000, 55500, 55000),
                        new Row("Boss entry", 7200, 10300, 0, 65300),
                        new Row("Thorn", 0, 83000, 0, 148300)), 2, 148300))
                .build();
    }
}
