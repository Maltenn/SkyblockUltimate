package io.github.maltenn.skyblockultimate.features.items;

import java.util.Map;

/** Absent kinds carry no evidence. Only explicit EMPTY entries clear a previously worn piece. */
record WornReading(String source, Map<WornKind, WornSlot> slots) {
    WornReading {
        slots = Map.copyOf(slots);
    }
}
