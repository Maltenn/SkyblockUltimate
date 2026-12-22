package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

record DragonCard(int alive, List<Row> rows) {
    record Row(DragonKind kind, boolean priority, String value, float fraction) {}

    static DragonCard preview() {
        return new DragonCard(1, List.of(new Row(DragonKind.RED, true, "3.4s", -1),
                new Row(DragonKind.BLUE, false, "620M", .62f)));
    }

    static String timer(long units, boolean ticks) {
        return ticks ? units + "t" : units / 10 + "." + units % 10 + "s";
    }

    static DragonCard read(DragonBoard board, DragonKind priority, double now, boolean ticks) {
        var rows = new ArrayList<Row>();
        for (var k : board.order) {
            var s = board.get(k);
            Row row;
            if (s.state == DragonBoard.State.SPAWNING) {
                long left = s.remaining(now);
                row = new Row(k, k == priority, timer(ticks ? left : (left + 1) / 2, ticks), -1);
            } else if (s.health > 0) {
                row = new Row(k, k == priority, MilestoneCard.number(s.health), (float) s.health / s.topHealth);
            } else continue;
            if (k == priority) rows.addFirst(row);
            else rows.add(row);
        }
        return rows.isEmpty() ? null : new DragonCard(board.count(DragonBoard.State.ALIVE), List.copyOf(rows));
    }

    Element render() {
        var body = new ArrayList<Element>();
        for (var row : rows) {
            Tone tone = row.priority ? Tone.ACCENT : Tone.NEUTRAL;
            body.add(Ui.row((row.priority ? "· " : "") + row.kind.label,
                    row.fraction < 0 ? "in " + row.value : row.value, tone));
            if (row.fraction >= 0) body.add(Ui.meter(row.fraction, tone));
        }
        return Ui.card(alive == 0 ? Ui.header("Dragons") : Ui.header("Dragons", Ui.value(alive + " alive")), body);
    }
}
