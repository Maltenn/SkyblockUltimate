package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import java.util.*;

final class AuctionMarks {
    private AuctionMarks() {}

    static Map<Integer, SlotDecoration> marks(Map<Integer, FairPrice.Verdict> verdicts, boolean text) {
        Map<Integer, SlotDecoration> marks = new HashMap<>();
        verdicts.forEach((slot, verdict) -> {
            int color = switch (verdict.level()) {
                case STEAL -> 0x7050FA7B;
                case CHEAP -> 0x4050FA7B;
                case OVER -> 0x40FF9E64;
                case FAR_OVER -> 0x70F7768E;
                case FAIR, UNKNOWN -> 0;
            };
            if (color == 0) return;
            if (verdict.uncertain()) color = (color & 0xFFFFFF) | ((color >>> 25) << 24);
            marks.put(slot, text ? new SlotDecoration(Optional.of(label(verdict.percent())), 0xFFFFFF,
                    OptionalInt.of(color)) : SlotDecoration.highlight(color));
        });
        return marks;
    }

    private static String label(long percent) {
        if (percent <= -100) return "−100";
        if (percent < 100) return (percent > 0 ? "+" : percent < 0 ? "−" : "") + Math.abs(percent) + "%";
        double ratio = 1 + percent / 100.0;
        if (ratio < 9.95) return String.format(Locale.ROOT, "%.1f×", ratio);
        return ratio >= 999.5 ? "999+" : Math.round(ratio) + "×";
    }
}
