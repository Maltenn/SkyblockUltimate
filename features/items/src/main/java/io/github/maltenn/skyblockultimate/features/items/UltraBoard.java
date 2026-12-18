package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.features.items.UltraFrame.Phase;
import java.util.*;

final class UltraBoard {
    private Phase phase = Phase.NONE;
    private SortedMap<Integer, Integer> numbers = Collections.emptySortedMap();
    private Map<Integer, Integer> last = Map.of();
    private int position;
    private boolean hidden;
    private boolean clicked;

    void accept(UltraFrame frame) {
        if (frame.phase() == Phase.NONE) return;
        if (frame.phase() == Phase.WATCH && phase != Phase.WATCH) {
            last = numbers;
            numbers = Collections.emptySortedMap();
            position = 0;
            hidden = clicked = false;
        }
        phase = frame.phase();
        if (frame.clash()) return;
        var visible = frame.numbers();
        if (visible.isEmpty()) {
            if (phase == Phase.REPEAT) hidden = true;
            return;
        }
        boolean known = numbers.entrySet().containsAll(visible.entrySet());
        if (hidden) {
            // Only a prefix revealed after the board cleared can confirm progress.
            if (known && visible.size() == visible.lastKey()) position = Math.max(position, visible.size());
        } else if (!clicked && !known && !last.entrySet().containsAll(visible.entrySet())) {
            // Replace the snapshot wholesale. Combining different ticks can invent a layout.
            numbers = visible;
        }
    }

    void clicked(int slot) {
        if (phase != Phase.REPEAT) return;
        clicked = true;
        if (next() != 0 && slot(next()) == slot) position++;
    }

    Phase phase() { return phase; }
    SortedMap<Integer, Integer> numbers() { return numbers; }
    int position() { return position; }
    int round() { return numbers.isEmpty() ? 0 : numbers.lastKey(); }
    boolean complete() { return !numbers.isEmpty() && numbers.size() == round(); }
    boolean done() { return complete() && position == round(); }
    int slot(int number) { return numbers.getOrDefault(number, -1); }

    // Zero is never a playable number.
    int next() { return phase == Phase.REPEAT && complete() && position < round() ? position + 1 : 0; }
    int after() { return next() > 0 && next() < round() ? next() + 1 : 0; }
}
