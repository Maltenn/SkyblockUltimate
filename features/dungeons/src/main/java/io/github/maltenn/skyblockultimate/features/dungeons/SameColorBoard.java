package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

final class SameColorBoard {
    record Board(Map<Integer, Integer> steps, int unknown) {}

    private static final TitleMatch TITLE = new TitleMatch(ColorPatterns.SAME);

    private SameColorBoard() {}

    static Optional<Board> read(Menu menu) {
        if (!TITLE.test(menu.title())) return Optional.empty();
        var steps = new HashMap<Integer, Integer>();
        int unknown = 0;
        for (var item : TerminalMenu.inner(menu)) {
            if (item.count() < 1) continue;
            var step = ColorCycle.step(item.itemId());
            if (step.isPresent()) steps.put(item.slot(), step.getAsInt());
            else if (item.itemId().endsWith("_glass_pane") || item.itemId().equals("minecraft:glass_pane")) unknown++;
        }
        return steps.isEmpty() ? Optional.empty() : Optional.of(new Board(Map.copyOf(steps), unknown));
    }
}
