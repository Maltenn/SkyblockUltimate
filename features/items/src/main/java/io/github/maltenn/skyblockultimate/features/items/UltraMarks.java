package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import java.util.*;

final class UltraMarks {
    private UltraMarks() {}

    static Map<Integer, SlotDecoration> marks(UltraBoard board, boolean numbers, boolean markNext,
                                               boolean lookAhead, boolean follow) {
        if (board.phase() != UltraFrame.Phase.REPEAT) return Map.of();
        var marks = new HashMap<Integer, SlotDecoration>();
        int next = follow && markNext ? board.next() : 0;
        int after = next > 0 && lookAhead ? board.after() : 0;
        board.numbers().forEach((number, slot) -> {
            if (follow && number <= board.position()) return;
            int tint = number == next ? 0x603adf86 : number == after ? 0x283adf86 : 0;
            if (numbers || tint != 0) {
                marks.put(slot, new SlotDecoration(numbers ? Optional.of(number.toString()) : Optional.empty(),
                        0xffffff, tint == 0 ? OptionalInt.empty() : OptionalInt.of(tint)));
            }
        });
        return marks;
    }
}
