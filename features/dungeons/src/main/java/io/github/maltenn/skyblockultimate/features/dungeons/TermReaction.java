package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;

enum TermReaction {
    SILENT, CLICK, DONE;

    /** Only compare populated snapshots of the same terminal. A refresh is not a click. */
    static TermReaction read(TermKind kind, Menu before, Menu after) {
        if (kind == TermKind.MELODY || before.slots() != after.slots()
                || before.items().size() != after.items().size()) return SILENT;
        MenuItem changed = null;
        for (var item : before.items()) {
            var next = after.item(item.slot()).orElse(null);
            if (item.equals(next)) continue;
            if (changed != null || next == null || item.count() != next.count()) return SILENT;
            changed = item;
        }
        if (changed == null) return SILENT;
        int slot = changed.slot();
        var next = after.item(slot).orElseThrow();
        return switch (kind) {
            case ORDER -> {
                var old = OrderBoard.read(before, 0).orElse(null);
                var board = OrderBoard.read(after, 0).orElse(null);
                if (old == null || board == null || !old.clear() || !old.nextSlots().contains(slot)
                        || board.done() != old.done() + 1) yield SILENT;
                yield accepted(board.left());
            }
            case PANES -> {
                var old = PaneBoard.read(before).orElse(null);
                var board = PaneBoard.read(after).orElse(null);
                if (old == null || board == null || old.slots() != board.slots()
                        || board.lit() != old.lit() + 1) yield SILENT;
                yield accepted(board.unlit());
            }
            case STARTS_WITH, COLOR -> {
                if (!changed.itemId().equals(next.itemId()) || !changed.name().equals(next.name())
                        || changed.glint() || !TerminalMenu.clicked(next)) yield SILENT;
                var targets = kind == TermKind.COLOR
                        ? ColorBoard.read(before).map(ColorBoard.Board::targets)
                        : StartsWith.read(before).map(StartsWith.Board::targets);
                yield targets.filter(list -> list.contains(slot))
                        .map(list -> accepted(list.size() - 1)).orElse(SILENT);
            }
            case SAME_COLOR -> {
                var board = SameColorBoard.read(before).orElse(null);
                if (board == null || !board.steps().containsKey(slot)) yield SILENT;
                var plan = ColorCycle.plan(board.steps(), true);
                int move = Integer.signum(plan.clicks().get(slot));
                if (move == 0 || !ColorCycle.adjacent(board.steps().get(slot), move, next.itemId())) yield SILENT;
                yield accepted(plan.total() - 1);
            }
            case MELODY -> SILENT;
        };
    }

    private static TermReaction accepted(int left) {
        return left == 0 ? DONE : CLICK;
    }
}
