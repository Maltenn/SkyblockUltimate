package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;

/** When each supply of this run came in, counted from Elle's start line. Nothing is kept without that line. */
final class SupplyTimes {
    record Row(long count, String player, long millis, boolean mine) {}

    private long started = -1;
    private List<Row> rows = List.of();

    void start(long now) {
        started = now;
        rows = List.of();
    }

    /** Whole seconds since the start, unless the start was missed. */
    OptionalLong seconds(long now) {
        return started < 0 ? OptionalLong.empty() : OptionalLong.of(Math.max(0, now - started) / 1000);
    }

    /** Hypixel's count names the supply, so a repeated line adds nothing. */
    void recovered(long count, String player, boolean mine, long now) {
        if (started < 0 || !rows.isEmpty() && count <= rows.getLast().count()) return;
        var next = new ArrayList<>(rows);
        next.add(new Row(count, player, Math.max(0, now - started), mine));
        rows = List.copyOf(next);
    }

    List<Row> rows() {
        return rows;
    }
}
