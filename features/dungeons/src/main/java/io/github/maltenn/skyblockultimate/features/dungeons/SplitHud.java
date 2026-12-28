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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

final class SplitHud {
    static final ValueKey<Table> TABLE = ValueKey.of("dungeon.split_table", Table.class);

    /** Finished and coming rows stand still while the live one counts, so their elements are kept. */
    private static final int KEPT = 64;
    private static final Map<Row, Element> COMPACT = new HashMap<>();
    private static final Map<Row, Element> DETAIL = new HashMap<>();

    private SplitHud() {}

    private static Element kept(Map<Row, Element> memo, Row row, Function<Row, Element> draw) {
        Element known = memo.get(row);
        if (known == null) {
            if (memo.size() >= KEPT) memo.clear();
            known = draw.apply(row);
            memo.put(row, known);
        }
        return known;
    }

    record Row(String name, long time, long best, long cumulative, long bestTotal) {
        Element detail() {
            return Ui.columns(name, Ui.value(format(time)), Ui.value(format(best)), Ui.value(format(cumulative)),
                    Ui.value(format(bestTotal)));
        }

        Element compact(boolean live) {
            Element now = Ui.value(live && time == 0 ? "0.00s" : format(time));
            if (best == 0 || (!live && time == 0)) return Ui.columns(name, now, Ui.value("–"));
            long difference = time - best;
            String text = SplitTime.signed(difference, true, "−") + "s";
            Tone tone = difference < 0 ? Tone.SUCCESS : difference > 0 ? Tone.DANGER : Tone.NEUTRAL;
            // How the running split goes is what the player looks for.
            return Ui.columns(name, now, live ? Ui.key(text, tone) : Ui.value(text, tone));
        }
    }

    record Table(List<Row> rows, int current, long sum) {
        /** Live split, the finished ones and the next. The details table replaces them, so no split shows twice. */
        Element card(boolean expanded) {
            Row live = rows.get(current);
            if (expanded) {
                return Ui.card(Ui.columnNames("time", "best", "total", "best total"), group(details()),
                        Ui.row("Sum of best", format(sum)));
            }
            List<Element> summary = new ArrayList<>();
            for (int i = 0; i < current; i++) {
                summary.add(kept(COMPACT, rows.get(i), row -> row.compact(false)));
            }
            if (current + 1 < rows.size()) {
                Row next = rows.get(current + 1);
                summary.add(Ui.columns("Next, " + next.name(), Ui.value("–"), Ui.value("best " + format(next.best()))));
            }
            return Ui.card(Ui.columnNames("time", "to best"), live.compact(true), group(summary));
        }

        private List<Element> details() {
            Row live = rows.get(current);
            List<Element> details = new ArrayList<>();
            for (int i = 0; i < rows.size(); i++) {
                details.add(i == current ? live.detail() : kept(DETAIL, rows.get(i), Row::detail));
            }
            return details;
        }
    }

    private static Element group(List<Element> rows) {
        return new Element.Flow(false, rows, Ui.ROW_GAP, Align.STRETCH);
    }

    private static String format(long millis) {
        return millis <= 0 ? "–" : millis >= 60_000 ? KuudraSplitCard.clock(millis) : SplitTime.seconds(millis, true) + "s";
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
                .content(v -> v.get(TABLE).map(t -> t.card(v.get(HudWidget.EXPANDED).orElse(false))).orElse(Element.EMPTY))
                .activity(TABLE)
                .preview(TABLE, new Table(List.of(new Row("Blood open", 24500, 25000, 24500, 25000),
                        new Row("Blood clear", 31000, 30000, 55500, 55000),
                        new Row("Boss entry", 7200, 10300, 0, 65300),
                        new Row("Thorn", 0, 83000, 0, 148300)), 2, 148300))
                .build();
    }
}
