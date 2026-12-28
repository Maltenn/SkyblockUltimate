package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

record DragonCard(int alive, int done, List<Row> rows) {
    record Row(DragonKind kind, boolean priority, String value, float fraction, boolean sprayed) {}

    static DragonCard preview() {
        return new DragonCard(1, 2, List.of(new Row(DragonKind.RED, true, "3.4s", -1, false),
                new Row(DragonKind.BLUE, false, "620M", .62f, true)));
    }

    static String timer(long units, boolean ticks) {
        return ticks ? units + "t" : units / 10 + "." + units % 10 + "s";
    }

    static DragonCard read(DragonBoard board, DragonKind priority, double now, boolean ticks, boolean whole) {
        var rows = new ArrayList<Row>();
        for (var k : board.order) {
            var s = board.get(k);
            Row row;
            if (s.state == DragonBoard.State.SPAWNING) {
                long left = s.remaining(now);
                row = new Row(k, k == priority, timer(ticks ? left : (left + 1) / 2, ticks), -1, false);
            } else if (s.health > 0) {
                row = new Row(k, k == priority, MilestoneCard.number(s.health), (float) s.health / s.topHealth, s.sprayed);
            } else continue;
            if (k == priority) rows.addFirst(row);
            else rows.add(row);
        }
        return rows.isEmpty() ? null : new DragonCard(board.count(DragonBoard.State.ALIVE),
                whole ? board.done() : 0, List.copyOf(rows));
    }

    Element render() {
        var body = new ArrayList<Element>();
        for (var row : rows) {
            String value = row.fraction < 0 ? "in " + row.value : row.value + " HP" + (row.sprayed ? " · Sprayed" : "");
            // The dragon to fight first stands on top and is the one coloured value.
            body.add(row.priority ? Ui.keyRow(row.kind.label, value) : Ui.row(row.kind.label, value));
            if (row.fraction >= 0) body.add(Ui.meter(row.fraction, Tone.ACCENT));
        }
        String count = done > 0 ? done + "/5 done" : alive > 0 ? alive + " alive" : "";
        return Ui.card(count.isEmpty() ? Ui.header("Dragons") : Ui.header("Dragons", Ui.value(count)), body);
    }
}
