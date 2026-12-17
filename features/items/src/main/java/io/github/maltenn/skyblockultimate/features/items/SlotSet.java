package io.github.maltenn.skyblockultimate.features.items;

import java.util.StringJoiner;

final class SlotSet {
    private long bits;

    static SlotSet parse(String text) {
        SlotSet set = new SlotSet();
        for (String token : text.split("[,\\s]+")) {
            try {
                int slot = Integer.parseInt(token);
                if (slot >= 0 && slot < 36) {
                    set.bits |= 1L << slot;
                }
            } catch (NumberFormatException ignored) {
                // Keep valid entries when editing the list by hand.
            }
        }
        return set;
    }

    boolean contains(int slot) {
        return slot >= 0 && slot < 36 && (bits & (1L << slot)) != 0;
    }

    boolean toggle(int slot) {
        if (slot < 0 || slot >= 36) return false;
        bits ^= 1L << slot;
        return contains(slot);
    }

    int size() {
        return Long.bitCount(bits);
    }

    String format() {
        StringJoiner result = new StringJoiner(",");
        for (int slot = 0; slot < 36; slot++) {
            if (contains(slot)) result.add(Integer.toString(slot));
        }
        return result.toString();
    }
}
