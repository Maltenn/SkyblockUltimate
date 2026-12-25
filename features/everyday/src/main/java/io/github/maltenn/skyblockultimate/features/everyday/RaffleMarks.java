package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.Optional;
import java.util.OptionalInt;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class RaffleMarks {
    private static final SlotDecoration OPEN = SlotDecoration.highlight(0x60F7768E);
    private static final SlotDecoration FINISHED = new SlotDecoration(Optional.of("✔"), 0x55FF88,
            OptionalInt.of(0x403adf86));

    static Map<Integer, SlotDecoration> build(List<RaffleRead.Slot> slots, boolean tasks, boolean prizes, boolean done) {
        var marks = new HashMap<Integer, SlotDecoration>();
        for (var slot : slots) {
            var tint = switch (slot.state()) {
                case TASK_OPEN -> tasks ? OPEN : null;
                case PRIZE_WAITING -> prizes ? OPEN : null;
                case TASK_DONE, PRIZE_CLAIMED -> done ? FINISHED : null;
            };
            if (tint != null) marks.put(slot.slot(), tint);
        }
        return marks;
    }

    private RaffleMarks() {}
}
