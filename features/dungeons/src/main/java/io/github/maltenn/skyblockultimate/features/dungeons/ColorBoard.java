package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class ColorBoard {
    record Board(String colour, List<Integer> targets, List<Integer> done, List<Integer> others, int unknown) {}

    private static final TitleMatch TITLE = new TitleMatch(ColorPatterns.SELECT);

    private ColorBoard() {}

    static Optional<Board> read(Menu menu) {
        if (!TITLE.test(menu.title())) return Optional.empty();
        var title = ColorPatterns.SELECT.compiled().matcher(menu.title());
        if (!title.matches()) return Optional.empty();
        var colour = DyeColours.fromTitle(TerminalMenu.clean(title.group("colour")));
        if (colour.isEmpty()) return Optional.empty();

        var targets = new ArrayList<Integer>();
        var done = new ArrayList<Integer>();
        var others = new ArrayList<Integer>();
        int unknown = 0;
        for (var item : TerminalMenu.inner(menu)) {
            if (item.count() < 1) continue;
            if (item.glint()) {
                done.add(item.slot());
                continue;
            }
            var dye = DyeColours.ofItem(item.itemId());
            if (dye.isEmpty()) unknown++;
            else if (dye.equals(colour)) targets.add(item.slot());
            else others.add(item.slot());
        }
        if (targets.isEmpty() && done.isEmpty() && others.isEmpty()) return Optional.empty();
        return Optional.of(new Board(colour.get(), List.copyOf(targets), List.copyOf(done), List.copyOf(others), unknown));
    }
}
