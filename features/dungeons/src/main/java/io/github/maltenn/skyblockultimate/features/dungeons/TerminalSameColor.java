package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

@RegisterFeature(id = "dungeons.terminal_same_color", islands = {"dungeon"})
public final class TerminalSameColor extends ColorTerminal<SameColorBoard.Board> {
    public static final Setting<Boolean> BOTH_WAYS = Setting.toggle("dungeons.terminal_same_color.both_ways", true);
    public static final Setting<Boolean> SHOW_BUTTON = Setting.toggle("dungeons.terminal_same_color.show_button", true);
    public static final Setting<Boolean> DIM_DONE = Setting.toggle("dungeons.terminal_same_color.dim_done", true);
    public static final Setting<Boolean> FLOOR7_ONLY = Setting.toggle("dungeons.terminal_same_color.floor7_only", true);
    public static final ValueKey<String> TARGET = ValueKey.of("dungeon.terminal_same_target", String.class);
    public static final ValueKey<Long> CLICKS = ValueKey.of("dungeon.terminal_same_clicks", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.terminal_same_left", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("dungeon.terminal_same_total", Long.class);

    private ValuePublisher<String> target;
    private ValuePublisher<Long> clicks;
    private ValuePublisher<Long> left;
    private ValuePublisher<Long> total;
    private int previousTarget;

    public TerminalSameColor() {
        super("same_color", ColorPatterns.SAME, FLOOR7_ONLY, List.of(BOTH_WAYS, SHOW_BUTTON, DIM_DONE));
    }

    @Override
    List<ValuePublisher<?>> publish(Values values) {
        target = values.publish(TARGET);
        clicks = values.publish(CLICKS);
        left = values.publish(LEFT);
        total = values.publish(TOTAL);
        return List.of(target, clicks, left, total);
    }

    @Override
    Optional<SameColorBoard.Board> read(Menu menu) {
        return SameColorBoard.read(menu);
    }

    @Override
    void prepare(SameColorBoard.Board board) {
        // Compare against the old goal. The new optimum already has panes of its own.
        boolean lostProgress = !board.steps().containsValue(previousTarget);
        var plan = ColorCycle.plan(board.steps(), settings.get(BOTH_WAYS));
        previousTarget = plan.target();
        boolean dim = settings.get(DIM_DONE);
        boolean button = settings.get(SHOW_BUTTON);
        int done = 0;
        for (var pane : plan.clicks().entrySet()) {
            int move = pane.getValue();
            if (move == 0) {
                done++;
                if (dim) marks.put(pane.getKey(), dim(TerminalMark.DONE));
            } else if (move < 0) {
                marks.put(pane.getKey(), SlotDecoration.text(-move + (button || words ? "R" : ""), 0xffb86b));
            } else {
                marks.put(pane.getKey(), new SlotDecoration(Optional.of(Integer.toString(move)),
                        0xffffff, OptionalInt.of(0x283adf86)));
            }
        }
        int count = board.steps().size();
        String colour = plan.colour();
        target.set(colour);
        clicks.set((long) plan.total());
        left.set((long) (count - done));
        total.set((long) count);
        progress(done, count, lostProgress, Map.of("terminal", "same_color",
                "clicks", (long) plan.total(), "total", (long) count, "colour", colour));
    }
}
