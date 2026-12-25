package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.*;

/** The marks of the live helpers in their default look, on a practice board. */
final class PracticeMarks {
    private static final SlotDecoration NEXT = SlotDecoration.highlight(0x403adf86);

    private final Map<Integer, SlotDecoration> marks = new HashMap<>();
    private PracticeBoard board;
    private TermClicks clicks;
    private int held;
    private long version = -1;

    /** @param version of the board, so that marks are only worked out when it changed */
    Optional<SlotDecoration> at(PracticeBoard board, long version, int slot) {
        if (this.board != board) {
            this.board = board;
            clicks = new TermClicks(TermKind.valueOf(board.kind().name()));
            held = -1;
            this.version = -1;
        }
        if (this.version != version) {
            this.version = version;
            clicks.server(board.asMenu());
            draw();
        }
        return Optional.ofNullable(marks.get(slot));
    }

    void click(int slot, int button, long now) {
        if (board != null && clicks.click(slot, button, true, now)) draw();
    }

    void tick(long now) {
        if (board != null && clicks.expire(now)) draw();
    }

    void clear() {
        board = null;
        marks.clear();
    }

    private void draw() {
        marks.clear();
        Menu view = clicks.view();
        switch (board.kind()) {
            case ORDER -> OrderBoard.read(view, 2).ifPresent(order -> {
                order.nextSlots().forEach(slot -> marks.put(slot, NEXT));
                for (int i = 0; i < order.followingSlots().size(); i++) {
                    marks.put(order.followingSlots().get(i), SlotDecoration.highlight(i == 0 ? 0x283adf86 : 0x183adf86));
                }
            });
            case PANES -> PaneBoard.read(view).flatMap(panes -> PaneSolver.solve(panes, PaneRule.SINGLE))
                    .ifPresent(this::next);
            case STARTS_WITH -> StartsWith.read(view).ifPresent(found -> next(found.targets()));
            case COLOR -> ColorBoard.read(view).ifPresent(found -> next(found.targets()));
            case SAME_COLOR -> SameColorBoard.read(view).ifPresent(found -> {
                var plan = ColorCycle.plan(found.steps(), true, held);
                held = plan.target();
                plan.clicks().forEach((slot, move) -> marks.put(slot, TerminalSameColor.mark(move, true)));
            });
            case MELODY -> MelodyBoard.read(view).ifPresent(melody -> {
                for (int slot : List.of(melody.target(), melody.button())) {
                    TerminalMelody.mark(melody, slot, true).ifPresent(mark -> marks.put(slot, mark));
                }
            });
        }
    }

    private void next(Collection<Integer> slots) {
        slots.forEach(slot -> marks.put(slot, NEXT));
    }
}
