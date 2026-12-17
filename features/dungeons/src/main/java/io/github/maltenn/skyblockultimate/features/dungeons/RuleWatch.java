package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.Optional;

final class RuleWatch {
    private RuleWatch() {}

    static Optional<PaneRule> evidence(PaneBoard.Board before, PaneBoard.Board after) {
        if (before.slots() != after.slots()) return Optional.empty();
        long flips = before.litMask() ^ after.litMask();
        if (Long.bitCount(flips) == 1) return Optional.of(PaneRule.SINGLE);
        for (var cell : before.cells()) {
            if ((flips & cell.bit()) != 0 && flips == before.cross(cell)) return Optional.of(PaneRule.CROSS);
        }
        return Optional.empty();
    }
}
