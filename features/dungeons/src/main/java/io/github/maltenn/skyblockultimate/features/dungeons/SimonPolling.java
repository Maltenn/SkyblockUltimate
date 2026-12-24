package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class SimonPolling {
    private final SimonBoard board;
    private final SimonSequence sequence;
    private Set<Vec3> lights;
    private Set<Vec3> buttons = Set.of();

    SimonPolling(SimonBoard board, SimonSequence sequence) {
        this.board = board;
        this.sequence = sequence;
    }

    /** True on a newly finalized stage, including a complete showing within one poll. */
    boolean update(Set<Vec3> lanterns, Set<Vec3> current, long now) {
        boolean finalized = false;
        var before = sequence.state();
        if (lights != null) {
            for (var pos : buttons) {
                if (!current.contains(pos) && board.cellOf(pos).isPresent()) sequence.buttonsGone(now);
            }
            var fresh = lanterns.stream().filter(p -> !lights.contains(p)).filter(board::flash).toList();
            boolean back = false;
            for (var pos : current) {
                if (!buttons.contains(pos) && board.button(pos)) back = true;
            }
            fresh.stream().sorted(Comparator.comparing(board::name)
                    .thenComparingDouble(Vec3::x).thenComparingDouble(Vec3::z).thenComparingDouble(Vec3::y))
                    .forEach(cell -> sequence.lit(cell, now));
            if (fresh.size() > 1) sequence.ambiguous(fresh.size(), now);
            if (back) {
                sequence.orderTies(Comparator.comparing(board::name), now);
                sequence.buttonsBack(now);
                finalized = before != SimonSequence.State.INPUT && sequence.state() == SimonSequence.State.INPUT;
            }
        }
        lights = Set.copyOf(lanterns);
        buttons = Set.copyOf(current);
        return finalized;
    }
}
