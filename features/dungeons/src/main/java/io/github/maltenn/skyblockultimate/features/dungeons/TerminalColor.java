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

@RegisterFeature(id = "dungeons.terminal_color", islands = {"dungeon"})
public final class TerminalColor extends ColorTerminal<ColorBoard.Board> {
    public static final Setting<Boolean> DIM_OTHERS = Setting.toggle("dungeons.terminal_color.dim_others", true);
    public static final Setting<Boolean> INSTANT = Setting.toggle("dungeons.terminal_color.instant", true).more();
    public static final Setting<Boolean> FLOOR7_ONLY = Setting.toggle("dungeons.terminal_color.floor7_only", true);
    public static final ValueKey<String> TARGET = ValueKey.of("dungeon.terminal_color_target", String.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.terminal_color_left", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("dungeon.terminal_color_total", Long.class);
    public static final ValueKey<Long> UNKNOWN = ValueKey.of("dungeon.terminal_color_unknown", Long.class);

    private ValuePublisher<String> target;
    private ValuePublisher<Long> left;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> unknown;

    public TerminalColor() {
        super("color", TermKind.COLOR, INSTANT, FLOOR7_ONLY, List.of(DIM_OTHERS));
    }

    @Override
    List<ValuePublisher<?>> publish(Values values) {
        target = values.publish(TARGET);
        left = values.publish(LEFT);
        total = values.publish(TOTAL);
        unknown = values.publish(UNKNOWN);
        return List.of(target, left, total, unknown);
    }

    @Override
    Optional<ColorBoard.Board> read(Menu menu) {
        return ColorBoard.read(menu);
    }

    @Override
    void prepare(ColorBoard.Board board) {
        for (int slot : board.targets()) marks.put(slot, TerminalMark.of(0x403adf86, TerminalMark.CLICK, words));
        if (settings.get(DIM_OTHERS)) {
            for (int slot : board.others()) marks.put(slot, dim(TerminalMark.WRONG));
        }
        int remaining = board.targets().size();
        int count = remaining + board.done().size();
        target.set(board.colour());
        left.set((long) remaining);
        total.set((long) count);
        unknown.set((long) board.unknown());
        progress(board.done().size(), count, board.done().isEmpty(), Map.of("terminal", "color",
                "left", (long) remaining, "total", (long) count, "colour", board.colour()));
    }
}
