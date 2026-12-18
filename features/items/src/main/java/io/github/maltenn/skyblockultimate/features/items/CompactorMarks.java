package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import java.util.Optional;

final class CompactorMarks {
    private CompactorMarks() {}

    static Optional<SlotDecoration> mark(CompactorReading.Device device) {
        return switch (device.status()) {
            case ON -> Optional.of(SlotDecoration.text("✔", TooltipLine.GREEN));
            case OFF -> Optional.of(SlotDecoration.text("✖", TooltipLine.RED));
            case UNKNOWN -> Optional.empty();
        };
    }
}
