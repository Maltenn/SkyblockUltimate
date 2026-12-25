package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.Optional;

/**
 * One moment of the Melody terminal. Magenta panes above and below mark a column, a lime pane runs along the row
 * being played, and that row's lime terracotta is the button (Odin MelodyHandler.kt).
 */
record MelodyBoard(int target, int row, int column, int button) {
    enum Step { WAIT, NEXT, NOW }

    static Optional<MelodyBoard> read(Menu menu) {
        if (TermKind.of(menu).filter(kind -> kind == TermKind.MELODY).isEmpty()) return Optional.empty();
        int magenta = -1;
        int lime = -1;
        int button = -1;
        for (var item : menu.items()) {
            switch (item.itemId()) {
                case "minecraft:magenta_stained_glass_pane" -> magenta = item.slot();
                case "minecraft:lime_stained_glass_pane" -> lime = Math.max(lime, item.slot());
                case "minecraft:lime_terracotta" -> button = Math.max(button, item.slot());
                default -> { }
            }
        }
        // Between two rows the parts can disagree for a moment: then nothing is marked.
        if (magenta < 0 || lime < 0 || button < 0 || button / 9 != lime / 9) return Optional.empty();
        return Optional.of(new MelodyBoard(magenta % 9, lime / 9, lime % 9, button));
    }

    /** The cell of this row under the marked column. */
    int goal() {
        return row * 9 + target;
    }

    /** Whether the click counts now or with the pane's next step. {@code before} tells where the pane is heading. */
    Step step(MelodyBoard before) {
        if (column == target) return Step.NOW;
        if (Math.abs(column - target) != 1) return Step.WAIT;
        // It turns around on the outer columns 1 and 5, so from there the only neighbour is next.
        int heading = column == 1 ? 1 : column == 5 ? -1
                : before == null || before.row != row ? 0 : Integer.signum(column - before.column);
        return heading == Integer.signum(target - column) ? Step.NEXT : Step.WAIT;
    }
}
