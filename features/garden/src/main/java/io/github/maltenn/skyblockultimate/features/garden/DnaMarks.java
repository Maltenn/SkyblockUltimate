package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import java.util.*;

final class DnaMarks {
    private DnaMarks() {}

    static Map<Integer, SlotDecoration> marks(DnaPlan plan, boolean numbers) {
        var result = new HashMap<Integer, SlotDecoration>();
        for (int i = 0; i < Math.min(plan.swapsLeft(), numbers ? 8 : 1); i++) {
            var swap = plan.swaps().get(i);
            var mark = i == 0 ? SlotDecoration.highlight(0x603adf86)
                    : SlotDecoration.text(Integer.toString(i + 1), 0xffffff);
            result.putIfAbsent(swap.first(), mark);
            result.putIfAbsent(swap.second(), mark);
        }
        return Map.copyOf(result);
    }
}
