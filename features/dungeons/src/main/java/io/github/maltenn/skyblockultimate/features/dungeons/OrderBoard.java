package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

final class OrderBoard {
    record Pane(int slot, int number, boolean done) {}

    record Board(List<Pane> panes, int total, int done, OptionalInt next,
                 List<Integer> nextSlots, List<Integer> followingSlots, boolean clear) {
        int left() {
            return total - done;
        }
    }

    private static final TitleMatch TITLE = new TitleMatch(OrderPatterns.TITLE);

    private OrderBoard() {}

    static boolean matches(Menu menu) {
        return TITLE.test(menu.title());
    }

    static Optional<Board> read(Menu menu, int ahead) {
        if (!matches(menu)) return Optional.empty();
        var panes = new ArrayList<Pane>();
        for (var item : TerminalMenu.inner(menu)) {
            String id = item.itemId();
            if (item.count() < 1 || !id.endsWith("glass_pane")) continue;
            String path = id.substring(id.indexOf(':') + 1);
            boolean lime = path.startsWith("lime_");
            if (lime || path.startsWith("red_")) {
                panes.add(new Pane(item.slot(), item.count(), lime || item.glint()));
            }
        }
        if (panes.isEmpty()) return Optional.empty();
        panes.sort(Comparator.comparingInt(Pane::number).thenComparingInt(Pane::slot));

        int done = 0;
        int previous = 0;
        int distinct = 0;
        boolean clear = true;
        var next = OptionalInt.empty();
        var targets = new ArrayList<Integer>();
        var following = new ArrayList<Integer>();
        for (Pane pane : panes) {
            if (pane.done()) {
                done++;
                continue;
            }
            if (pane.number() == previous) {
                clear = false;
            } else {
                distinct++;
                previous = pane.number();
            }
            if (distinct == 1) {
                next = OptionalInt.of(pane.number());
                targets.add(pane.slot());
            } else if (distinct - 1 <= ahead) {
                following.add(pane.slot());
            }
        }
        return Optional.of(new Board(List.copyOf(panes), panes.size(), done, next,
                List.copyOf(targets), List.copyOf(following), clear));
    }
}
