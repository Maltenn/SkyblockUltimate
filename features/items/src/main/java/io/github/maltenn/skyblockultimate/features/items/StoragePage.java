package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Function;

record StoragePage(PageId id, String title, int size, List<Slot> slots, long seenMillis) {
    record Slot(int index, String itemId, Optional<String> skyblockId, int count, String name, List<String> lore,
                List<String> searchLore) {
        Slot(int index, String itemId, Optional<String> skyblockId, int count, String name, List<String> lore) {
            this(index, itemId, skyblockId, count, name, lore, List.of());
        }
        Slot(int index, String itemId, Optional<String> skyblockId, int count, String name) {
            this(index, itemId, skyblockId, count, name, List.of());
        }

        Slot {
            lore = excerpt(lore);
            searchLore = lore.stream().map(line -> line.toLowerCase(java.util.Locale.ROOT)).toList();
            if (name.length() > 64) {
                name = name.substring(0, Character.isHighSurrogate(name.charAt(63)) ? 63 : 64);
            }
        }
    }

    private static List<String> excerpt(List<String> lines) {
        var out = new java.util.ArrayList<String>();
        int remaining = 256;
        for (String line : lines) {
            if (out.size() == 12 || remaining <= 0) break;
            var plain = new StringBuilder();
            for (int i = 0; i < line.length() && remaining > 0;) {
                int cp = line.codePointAt(i);
                i += Character.charCount(cp);
                if (cp == '§') {
                    i++;
                } else if (Character.charCount(cp) <= remaining) {
                    plain.appendCodePoint(cp);
                    remaining -= Character.charCount(cp);
                } else break;
            }
            out.add(plain.toString());
            remaining--;
        }
        return List.copyOf(out);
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
