package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;

/** Index built alongside the lights, so a click needs no scan of the menu. */
final class ChronoMarks {
    private final Map<String, Optional<ChronoColor>> names = new HashMap<>();
    private final Map<ChronoColor, List<Integer>> slots = new EnumMap<>(ChronoColor.class);

    void index(MenuItem item, ChronoColor color) {
        names.merge(item.name(), Optional.of(color), (a, b) -> a.equals(b) ? a : Optional.empty());
        slots.computeIfAbsent(color, ignored -> new ArrayList<>()).add(item.slot());
    }

    Optional<ChronoColor> button(String name) { return names.getOrDefault(name, Optional.empty()); }

    Map<Integer, SlotDecoration> marks(ChronoBoard board, boolean lookAhead) {
        var marks = new HashMap<Integer, SlotDecoration>();
        board.next().ifPresent(color -> {
            int run = board.nextRun();
            var tint = new SlotDecoration(run > 1 ? Optional.of("x" + run) : Optional.empty(),
                    0xffffff, OptionalInt.of(0x603adf86));
            for (int slot : slots.getOrDefault(color, List.of())) marks.put(slot, tint);
        });
        if (lookAhead) board.after().ifPresent(color -> {
            for (int slot : slots.getOrDefault(color, List.of())) {
                marks.put(slot, SlotDecoration.highlight(0x283adf86));
            }
        });
        return Map.copyOf(marks);
    }
}
