package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Function;

record StoragePage(PageId id, String title, int size, List<Slot> slots, long seenMillis) {
    record Slot(int index, String itemId, Optional<String> skyblockId, int count, String name) {
        Slot {
            if (name.length() > 64) {
                name = name.substring(0, Character.isHighSurrogate(name.charAt(63)) ? 63 : 64);
            }
        }
    }

    StoragePage {
        slots = List.copyOf(slots);
    }

    int used() { return slots.size(); }
    int free() { return size - used(); }
    boolean full() { return free() == 0; }

    record Value(double coins, boolean partial) {}

    Value value(Function<String, OptionalDouble> prices) {
        double coins = 0;
        boolean partial = false;
        for (Slot slot : slots) {
            if (slot.skyblockId().isEmpty()) continue;
            OptionalDouble price = prices.apply(slot.skyblockId().get());
            if (price.isEmpty()) partial = true;
            else coins += price.getAsDouble() * slot.count();
        }
        return new Value(coins, partial);
    }
}
